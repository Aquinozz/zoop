"use client";

import { useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { ArrowRight, CalendarDays, Check, ChevronLeft, ChevronRight, Clock, Mail, MapPin, Phone, ShieldCheck, Star } from "lucide-react";

import { PublicHeader } from "@/components/zoop/public-header";
import { EmptyState, LoadingState, Modal, PersonAvatar, PetAvatar, StarRating, StatusPill, SuccessMark } from "@/components/zoop/ui";
import { agendamentoService, petService, prestadorService } from "@/lib/services";
import { useAuth } from "@/lib/auth";
import { capitalize, errorMessage, formatPrestadorType, formatRating, formatShortDate, initialsOf, sameDay, splitServicos, toBackendDateTime } from "@/lib/format";
import type { PetResponseDto, PrestadorResponseDto, ReviewResponseDto } from "@/lib/types";

const WEEKDAYS = ["D", "S", "T", "Q", "Q", "S", "S"];
const SLOT_MINUTES = 30;
const REVIEWS_PAGE_SIZE = 5;

/** Extrai a primeira faixa "HH:mm - HH:mm" do horário informado pelo prestador; usa 08h–18h se não houver. */
function workingRange(horario?: string) {
  const match = horario?.match(/(\d{1,2})[:h](\d{2})?\s*(?:-|–|às|a|até)\s*(\d{1,2})[:h](\d{2})?/i);
  if (!match) return { start: 8 * 60, end: 18 * 60 };
  const start = Number(match[1]) * 60 + Number(match[2] ?? 0);
  const end = Number(match[3]) * 60 + Number(match[4] ?? 0);
  return end > start ? { start, end } : { start: 8 * 60, end: 18 * 60 };
}

function slotsFor(day: Date, horario?: string) {
  const { start, end } = workingRange(horario);
  const now = new Date();
  const slots: string[] = [];
  for (let minutes = start; minutes + SLOT_MINUTES <= end; minutes += SLOT_MINUTES) {
    const slot = new Date(day);
    slot.setHours(Math.floor(minutes / 60), minutes % 60, 0, 0);
    if (slot.getTime() > now.getTime() + 30 * 60 * 1000) {
      slots.push(`${String(slot.getHours()).padStart(2, "0")}:${String(slot.getMinutes()).padStart(2, "0")}`);
    }
  }
  return slots;
}

const toMinutes = (time: string) => {
  const [hours, minutes] = time.split(":").map(Number);
  return hours * 60 + minutes;
};

/** Um horário está ocupado se já existe agendamento começando a menos de um atendimento de distância (mesma regra do backend). */
function isTaken(slot: string, busy: string[]) {
  return busy.some((time) => Math.abs(toMinutes(time) - toMinutes(slot)) < SLOT_MINUTES);
}

const isoDay = (date: Date) =>
  `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;

function startOfDay(date: Date) {
  const copy = new Date(date);
  copy.setHours(0, 0, 0, 0);
  return copy;
}

export default function ProfessionalProfilePage() {
  const router = useRouter();
  const params = useParams<{ id: string }>();
  const id = Number(params?.id);
  const { isAuthenticated, isHydrated, user, tutorId } = useAuth();
  const isTutor = user?.role === "ROLE_TUTOR";
  const [prestador, setPrestador] = useState<PrestadorResponseDto | null>(null);
  const [loading, setLoading] = useState(Boolean(id));
  const [notFound, setNotFound] = useState(!id);
  const [pets, setPets] = useState<PetResponseDto[]>([]);
  const [petId, setPetId] = useState<number | null>(null);
  const [servico, setServico] = useState("");
  const today = useMemo(() => startOfDay(new Date()), []);
  const [month, setMonth] = useState(() => new Date(today.getFullYear(), today.getMonth(), 1));
  const [day, setDay] = useState<Date | null>(null);
  const [time, setTime] = useState("");
  const [domiciliar, setDomiciliar] = useState(false);
  const [endereco, setEndereco] = useState("");
  const [confirmed, setConfirmed] = useState<Date | null>(null);
  const [bookingError, setBookingError] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!id) return;
    prestadorService
      .buscarPorId(id)
      .then((found) => {
        setPrestador(found);
        setServico(splitServicos(found.servicos)[0] ?? "");
      })
      .catch(() => setNotFound(true))
      .finally(() => setLoading(false));
  }, [id]);

  useEffect(() => {
    if (!isAuthenticated || !isTutor) return;
    petService
      .listar()
      .then((list) => {
        setPets(list);
        if (list.length) setPetId(list[0].id);
      })
      .catch(() => setPets([]));
  }, [isAuthenticated, isTutor]);

  const services = useMemo(() => splitServicos(prestador?.servicos), [prestador]);
  const slots = useMemo(() => (day ? slotsFor(day, prestador?.horarioFuncionamento) : []), [day, prestador]);
  const [reviews, setReviews] = useState<ReviewResponseDto[]>([]);
  const [reviewTotal, setReviewTotal] = useState(0);
  const [reviewPage, setReviewPage] = useState(0);
  const [loadingReviews, setLoadingReviews] = useState(false);

  // Avaliações públicas, 5 por vez; "ver mais" acrescenta a próxima página.
  function loadReviews(page: number) {
    if (!id) return;
    setLoadingReviews(true);
    prestadorService
      .avaliacoes(id, page, REVIEWS_PAGE_SIZE)
      .then((data) => {
        setReviews((current) => (page === 0 ? data.itens : [...current, ...data.itens]));
        setReviewTotal(data.total);
        setReviewPage(page);
      })
      .catch(() => undefined)
      .finally(() => setLoadingReviews(false));
  }

  useEffect(() => {
    if (!id) return;
    let cancelled = false;
    prestadorService
      .avaliacoes(id, 0, REVIEWS_PAGE_SIZE)
      .then((data) => {
        if (cancelled) return;
        setReviews(data.itens);
        setReviewTotal(data.total);
        setReviewPage(0);
      })
      .catch(() => undefined);
    return () => { cancelled = true; };
  }, [id]);

  const [busy, setBusy] = useState<string[]>([]);
  const [busyVersion, setBusyVersion] = useState(0);

  // Horários já ocupados do profissional no dia escolhido (recarrega após agendar ou em caso de conflito).
  useEffect(() => {
    if (!day || !id) return;
    let cancelled = false;
    prestadorService
      .horariosOcupados(id, isoDay(day))
      .then((list) => { if (!cancelled) setBusy(list); })
      .catch(() => { if (!cancelled) setBusy([]); });
    return () => { cancelled = true; };
  }, [day, id, busyVersion]);


  const calendar = useMemo(() => {
    const offset = month.getDay();
    const total = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate();
    return [
      ...Array.from({ length: offset }, () => null),
      ...Array.from({ length: total }, (_, index) => new Date(month.getFullYear(), month.getMonth(), index + 1)),
    ];
  }, [month]);

  const canGoBack = month.getFullYear() > today.getFullYear() || month.getMonth() > today.getMonth();

  function shiftMonth(delta: number) {
    setMonth((current) => new Date(current.getFullYear(), current.getMonth() + delta, 1));
  }

  function pickDay(value: Date) {
    setBusy([]);
    setDay(value);
    setTime("");
    setBookingError("");
  }

  async function confirmBooking() {
    setBookingError("");
    if (!isAuthenticated) {
      router.push("/entrar");
      return;
    }
    if (!isTutor || !tutorId) {
      setBookingError("Somente contas de tutor podem agendar atendimentos.");
      return;
    }
    if (!prestador) return;
    if (!petId) {
      setBookingError("Cadastre um pet para poder agendar.");
      return;
    }
    if (!day || !time) {
      setBookingError("Escolha o dia e o horário do atendimento.");
      return;
    }
    if (domiciliar && !endereco.trim()) {
      setBookingError("Informe o endereço para o atendimento domiciliar.");
      return;
    }
    const [hours, minutes] = time.split(":").map(Number);
    const dataHora = new Date(day);
    dataHora.setHours(hours, minutes, 0, 0);
    setSaving(true);
    try {
      await agendamentoService.criar({
        tutorId,
        petId,
        prestadorId: prestador.id,
        dataHora: toBackendDateTime(dataHora),
        servico: servico || undefined,
        atendimentoDomiciliar: domiciliar,
        enderecoAtendimento: domiciliar ? endereco.trim() : undefined,
      });
      setConfirmed(dataHora);
      setTime("");
      setBusyVersion((version) => version + 1);
    } catch (err) {
      setBookingError(errorMessage(err, "Não foi possível concluir o agendamento."));
      // Se outra pessoa pegou o horário nesse meio-tempo, atualiza a grade.
      setTime("");
      setBusyVersion((version) => version + 1);
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <div className="zoop-public-page"><PublicHeader /><main className="zoop-profile-page"><LoadingState label="Carregando perfil..." /></main></div>;
  }

  if (notFound || !prestador) {
    return (
      <div className="zoop-public-page">
        <PublicHeader />
        <main className="zoop-profile-page">
          <div className="zoop-panel">
            <EmptyState title="Profissional não encontrado" description="O perfil que você procura não existe ou foi removido." action={<Link className="zoop-primary-button" href="/servicos">Ver profissionais</Link>} />
          </div>
        </main>
      </div>
    );
  }

  const name = prestador.nomePrestador;
  const hasRating = (prestador.avaliacaoMedia ?? 0) > 0;
  const selectedPet = pets.find((pet) => pet.id === petId);

  return (
    <div className="zoop-public-page">
      <PublicHeader />
      <main className="zoop-profile-page zoop-stagger">
        <div className="zoop-breadcrumb zoop-reveal"><Link href="/servicos">Profissionais</Link><ChevronRight /><span>{name}</span></div>
        <div className="zoop-profile-layout">
          <section className="zoop-profile-main">
            <article className="zoop-panel zoop-professional-hero zoop-reveal">
              <div className={`zoop-doctor-portrait ${prestador.bannerUrl ? "has-banner" : ""}`}>
                {prestador.bannerUrl && (
                  // eslint-disable-next-line @next/next/no-img-element
                  <img className="zoop-doctor-portrait__banner" src={prestador.bannerUrl} alt="" />
                )}
                <PersonAvatar initials={initialsOf(name)} name={name} tone="teal" size="lg" photoUrl={prestador.fotoUrl} />
              </div>
              <div>
                <span className="zoop-eyebrow">Perfil profissional</span>
                <h1>{name}</h1>
                <h2>{formatPrestadorType(prestador.type)}</h2>
                <StatusPill><ShieldCheck /> Profissional verificado</StatusPill>
                <p className="zoop-profile-rating"><Star fill="currentColor" /> <b>{formatRating(prestador.avaliacaoMedia)}</b> {hasRating ? "avaliação média" : "— ainda sem avaliações"}</p>
                <p><MapPin /> {[prestador.bairro, prestador.cidade].filter(Boolean).join(", ") || "Local não informado"}</p>
                {prestador.horarioFuncionamento && <p><Clock /> {prestador.horarioFuncionamento}</p>}
                {prestador.telefone && <p><Phone /> {prestador.telefone}</p>}
                <p><Mail /> {prestador.email}</p>
                <hr />
                <h3>Sobre</h3>
                <p>{prestador.descricao || "Profissional da rede Zoop."}</p>
                {services.length > 0 && <div className="zoop-profile-tags">{services.map((tag) => <span key={tag}>{tag}</span>)}</div>}
              </div>
            </article>

            <section className="zoop-panel zoop-profile-rating-card zoop-reveal">
              <strong>{formatRating(prestador.avaliacaoMedia)}</strong>
              <div>
                {hasRating ? <StarRating value={prestador.avaliacaoMedia ?? 0} /> : <span className="zoop-stars zoop-stars__empty">★★★★★</span>}
                <p>{hasRating ? "Média das avaliações feitas por tutores após atendimentos concluídos." : "Este profissional ainda não recebeu avaliações. Elas aparecem depois dos atendimentos concluídos."}</p>
              </div>
            </section>

            {reviews.length > 0 && (
              <section className="zoop-panel zoop-public-reviews zoop-reveal" aria-label="Avaliações de tutores">
                <div className="zoop-panel__heading"><h2>Avaliações</h2><span className="zoop-form-count">{reviewTotal}</span></div>
                {reviews.map((review) => (
                  <article key={review.id}>
                    <PersonAvatar initials={initialsOf(review.tutorNome)} name={review.tutorNome} tone="rose" size="sm" photoUrl={review.tutorFotoUrl} />
                    <div>
                      <strong>{review.tutorNome}</strong>
                      <small>{formatShortDate(review.dataCriacao)}</small>
                      <StarRating value={review.nota} />
                      {review.comentario && <p>{review.comentario}</p>}
                    </div>
                  </article>
                ))}
                {reviews.length < reviewTotal && (
                  <button className="zoop-secondary-button" type="button" onClick={() => loadReviews(reviewPage + 1)} disabled={loadingReviews}>
                    {loadingReviews ? "Carregando..." : "Ver mais avaliações"}
                  </button>
                )}
              </section>
            )}
          </section>

          <aside className="zoop-panel zoop-booking-card zoop-reveal">
            <div className="zoop-panel__heading"><h2>Agendar atendimento</h2><CalendarDays /></div>
            {services.length > 0 && (
              <label><span>Serviço</span><select value={servico} onChange={(event) => setServico(event.target.value)}>{services.map((tag) => <option key={tag} value={tag}>{tag}</option>)}</select></label>
            )}
            <div className="zoop-booking-calendar">
              <div>
                <button type="button" aria-label="Mês anterior" onClick={() => shiftMonth(-1)} disabled={!canGoBack}><ChevronLeft /></button>
                <strong>{capitalize(month.toLocaleDateString("pt-BR", { month: "long", year: "numeric" }))}</strong>
                <button type="button" aria-label="Próximo mês" onClick={() => shiftMonth(1)}><ChevronRight /></button>
              </div>
              <div className="zoop-calendar__week">{WEEKDAYS.map((label, index) => <span key={index}>{label}</span>)}</div>
              <div>
                {calendar.map((value, index) => value ? (
                  <button
                    className={day && sameDay(day, value) ? "is-selected" : value >= today ? "is-available" : ""}
                    type="button"
                    disabled={value < today}
                    onClick={() => pickDay(value)}
                    key={value.toISOString()}
                    aria-label={value.toLocaleDateString("pt-BR", { day: "numeric", month: "long" })}
                  >
                    {value.getDate()}
                  </button>
                ) : <span key={`empty-${index}`} />)}
              </div>
            </div>
            <fieldset>
              <legend>{day ? `Horários em ${day.toLocaleDateString("pt-BR", { day: "2-digit", month: "long" })}` : "Escolha um dia para ver os horários"}</legend>
              {day && (slots.length ? (
                <div className="zoop-time-grid">
                  {slots.map((value) => {
                    const taken = isTaken(value, busy);
                    return (
                      <button className={taken ? "is-taken" : time === value ? "is-selected" : ""} type="button" disabled={taken} onClick={() => setTime(value)} key={value} aria-label={taken ? `${value} — ocupado` : value} title={taken ? "Horário ocupado" : undefined}>
                        {value}
                      </button>
                    );
                  })}
                </div>
              ) : <p className="zoop-booking-hint">Não há horários disponíveis neste dia.</p>)}
            </fieldset>
            {isHydrated && isAuthenticated && isTutor && (
              <label>
                <span>Para qual pet?</span>
                {pets.length ? (
                  <select className="zoop-pet-selector" value={petId ?? ""} onChange={(event) => setPetId(Number(event.target.value))}>{pets.map((pet) => <option key={pet.id} value={pet.id}>{pet.nome}</option>)}</select>
                ) : (
                  <Link className="zoop-pet-selector" href="/tutor/pets"><PetAvatar size="sm" /> Cadastrar um pet <ChevronRight /></Link>
                )}
              </label>
            )}
            <label className="zoop-booking-check"><input type="checkbox" checked={domiciliar} onChange={(event) => setDomiciliar(event.target.checked)} /> Atendimento domiciliar</label>
            {domiciliar && (
              <label><span>Endereço do atendimento</span><input className="zoop-booking-input" value={endereco} onChange={(event) => setEndereco(event.target.value)} placeholder="Rua, número, bairro" /></label>
            )}
            {bookingError && <p className="zoop-auth-error" role="alert">{bookingError}</p>}
            {isHydrated && isAuthenticated && !isTutor ? (
              <p className="zoop-booking-hint">Entre com uma conta de tutor para agendar.</p>
            ) : (
              <button className="zoop-primary-button" type="button" disabled={saving} onClick={confirmBooking}>
                {!isAuthenticated ? "Entrar para agendar" : saving ? "Agendando..." : "Solicitar agendamento"} <ArrowRight />
              </button>
            )}
            <small><ShieldCheck /> O profissional confirma o horário após a solicitação.</small>
          </aside>
        </div>
      </main>

      {confirmed && (
        <Modal onClose={() => setConfirmed(null)} className="zoop-success-modal" labelledBy="booking-success-title">
          <SuccessMark label="Solicitação enviada" />
          <span className="zoop-eyebrow">Tudo certo!</span>
          <h2 id="booking-success-title">Solicitação enviada</h2>
          <p>{servico ? `${servico} com ` : "Atendimento com "}{name} em {confirmed.toLocaleDateString("pt-BR", { day: "2-digit", month: "long" })}, às {confirmed.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })}.</p>
          <div><PetAvatar size="md" name={selectedPet?.nome} photoUrl={selectedPet?.fotoUrl} /><span><strong>{selectedPet?.nome}</strong><small>Aguardando confirmação do profissional.</small></span></div>
          <Link className="zoop-primary-button" href="/tutor/agendamentos"><Check /> Ver meus agendamentos</Link>
        </Modal>
      )}
    </div>
  );
}
