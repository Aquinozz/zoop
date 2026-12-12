"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { ArrowRight, CalendarDays, Check, ChevronLeft, ChevronRight, Clock, Heart, Mail, MapPin, MessageCircle, Phone, ShieldCheck, Star } from "lucide-react";

import { MapaLocal, type Ponto } from "@/components/zoop/map";
import { PublicShell } from "@/components/zoop/public-header";
import { EmptyState, LoadingState, Modal, PersonAvatar, PetAvatar, StarRating, StatusPill, SuccessMark } from "@/components/zoop/ui";
import { agendamentoService, chatService, favoritoService, petService, prestadorService } from "@/lib/services";
import { agendaDoServico, diaDisponivel, DURACOES, isoDay, isTaken, SLOT_MINUTES, slotsFor } from "@/lib/agenda";
import { useAuth } from "@/lib/auth";
import { capitalize, errorMessage, formatDuracao, formatPrestadorType, formatPreco, formatRating, formatShortDate, initialsOf, itemDePreco, prazoDeCancelamento, precoDoServico, sameDay, splitServicos, toBackendDateTime } from "@/lib/format";
import type { PetResponseDto, PrestadorResponseDto, ReviewResponseDto } from "@/lib/types";

const WEEKDAYS = ["D", "S", "T", "Q", "Q", "S", "S"];
const REVIEWS_PAGE_SIZE = 5;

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
  /** null: não é tutor ou a lista não carregou. */
  const [favorito, setFavorito] = useState<boolean | null>(null);
  const [servico, setServico] = useState("");
  const [duracaoPedida, setDuracaoPedida] = useState(60);
  const today = useMemo(() => startOfDay(new Date()), []);
  const [month, setMonth] = useState(() => new Date(today.getFullYear(), today.getMonth(), 1));
  const [day, setDay] = useState<Date | null>(null);
  const [time, setTime] = useState("");
  const [domiciliar, setDomiciliar] = useState(false);
  const [semanas, setSemanas] = useState(1);
  const [endereco, setEndereco] = useState("");
  const [ponto, setPonto] = useState<Ponto | null>(null);
  const [confirmed, setConfirmed] = useState<Date | null>(null);
  const [bookingError, setBookingError] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!id) return;
    prestadorService
      .buscarPorId(id)
      .then((found) => setPrestador(found))
      .catch(() => setNotFound(true))
      .finally(() => setLoading(false));
  }, [id]);

  useEffect(() => {
    if (!isAuthenticated || !isTutor) return;
    petService
      .listar()
      .then((list) => {
        setPets(list);
        // "Agendar de novo" (histórico) chega com ?pet=&servico=: já vem com o mesmo pet e serviço.
        const petPedido = Number(new URLSearchParams(window.location.search).get("pet"));
        if (list.length) setPetId(list.find((pet) => pet.id === petPedido)?.id ?? list[0].id);
      })
      .catch(() => setPets([]));
    favoritoService.listar().then((lista) => setFavorito(lista.some((item) => item.id === Number(id)))).catch(() => setFavorito(null));
  }, [isAuthenticated, isTutor, id]);

  async function alternarFavorito() {
    const novo = !favorito;
    setFavorito(novo);
    try {
      await (novo ? favoritoService.favoritar(Number(id)) : favoritoService.desfavoritar(Number(id)));
    } catch {
      setFavorito(!novo);
    }
  }

  const services = useMemo(() => splitServicos(prestador?.servicos), [prestador]);
  useEffect(() => {
    const pedido = new URLSearchParams(window.location.search).get("servico");
    // eslint-disable-next-line react-hooks/set-state-in-effect
    if (pedido && services.includes(pedido)) setServico(pedido);
  }, [services]);
  // O serviço é opcional. Escolhido, valem os dias e horários dele (se o profissional deu um horário próprio).
  const agenda = useMemo(() => agendaDoServico(prestador, servico), [prestador, servico]);
  const horarioProprio = agenda !== prestador;
  // Serviço cobrado por hora: o tutor escolhe a duração e vê o total. Os outros duram os 30 minutos de sempre.
  const precoEscolhido = servico ? itemDePreco(prestador?.precos, servico) : undefined;
  const porHora = !!precoEscolhido?.porHora;
  const duracao = porHora ? duracaoPedida : SLOT_MINUTES;
  const slots = useMemo(() => (day ? slotsFor(day, agenda, undefined, duracao) : []), [day, agenda, duracao]);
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
  const [confirmados, setConfirmados] = useState<string[]>([]);
  const [busyVersion, setBusyVersion] = useState(0);

  // Horários já ocupados do profissional no dia escolhido (recarrega após agendar ou em caso de conflito).
  // Os confirmados nem aparecem; os outros ocupados (aguardando confirmação ou propostos) ficam cinza.
  // Com o serviço, a clínica que atende serviços diferentes juntos só conta os horários do mesmo serviço.
  useEffect(() => {
    if (!day || !id) return;
    let cancelled = false;
    prestadorService
      .horariosOcupados(id, isoDay(day), servico)
      .then((list) => { if (!cancelled) setBusy(list); })
      .catch(() => { if (!cancelled) setBusy([]); });
    prestadorService
      .horariosConfirmados(id, isoDay(day), servico)
      .then((list) => { if (!cancelled) setConfirmados(list); })
      .catch(() => { if (!cancelled) setConfirmados([]); });
    return () => { cancelled = true; };
  }, [day, id, servico, busyVersion]);
  const horarios = slots.filter((value) => !isTaken(value, confirmados, duracao));

  // No celular e no tablet o formulário fica no fim da página: o atalho fixo some quando ele aparece na tela.
  const bookingRef = useRef<HTMLElement>(null);
  const [bookingVisible, setBookingVisible] = useState(false);
  useEffect(() => {
    const card = bookingRef.current;
    if (!card || typeof IntersectionObserver === "undefined") return;
    const observer = new IntersectionObserver(([entry]) => setBookingVisible(entry.isIntersecting), { threshold: 0.1 });
    observer.observe(card);
    return () => observer.disconnect();
  }, [prestador, loading]);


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

  // Trocar o serviço muda os dias e horários livres: o horário escolhido sai, e o dia também se o serviço não atende nele.
  function pickServico(value: string) {
    setServico(value);
    setTime("");
    setBookingError("");
    if (day && !diaDisponivel(day, agendaDoServico(prestador, value))) setDay(null);
  }

  async function abrirConversa() {
    if (!isAuthenticated) {
      router.push("/entrar");
      return;
    }
    try {
      const conversa = await chatService.iniciar(prestador!.id);
      router.push(`/mensagens?c=${conversa.id}`);
    } catch (err) {
      setBookingError(errorMessage(err, "Não foi possível abrir a conversa."));
    }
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
    if (domiciliar && !ponto) {
      setBookingError("Escolha o endereço nas sugestões ou marque o local no mapa.");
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
        duracaoMinutos: porHora ? duracao : undefined,
        repetirSemanas: semanas > 1 ? semanas : undefined,
        atendimentoDomiciliar: domiciliar,
        enderecoAtendimento: domiciliar ? endereco.trim() : undefined,
        latitudeAtendimento: domiciliar ? ponto?.lat : undefined,
        longitudeAtendimento: domiciliar ? ponto?.lng : undefined,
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
    return <PublicShell><div className="zoop-profile-page"><LoadingState label="Carregando perfil..." /></div></PublicShell>;
  }

  if (notFound || !prestador) {
    return (
      <PublicShell>
        <div className="zoop-profile-page">
          <div className="zoop-panel">
            <EmptyState title="Profissional não encontrado" description="O perfil que você procura não existe ou foi removido." action={<Link className="zoop-primary-button" href="/servicos">Ver profissionais</Link>} />
          </div>
        </div>
      </PublicShell>
    );
  }

  const name = prestador.nomePrestador;
  const hasRating = (prestador.avaliacaoMedia ?? 0) > 0;
  const selectedPet = pets.find((pet) => pet.id === petId);

  return (
    <PublicShell>
      <div className="zoop-profile-page zoop-stagger">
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
                {prestador.verificado !== false && <StatusPill><ShieldCheck /> Profissional verificado</StatusPill>}
                <p className="zoop-profile-rating"><Star fill="currentColor" /> <b>{formatRating(prestador.avaliacaoMedia)}</b> {hasRating ? "avaliação média" : "— ainda sem avaliações"}</p>
                <p><MapPin /> {[prestador.bairro, prestador.cidade].filter(Boolean).join(", ") || "Local não informado"}</p>
                {prestador.horarioFuncionamento && <p><Clock /> {prestador.horarioFuncionamento}</p>}
                {prestador.telefone && <p><Phone /> {prestador.telefone}</p>}
                <p><Mail /> {prestador.email}</p>
                {prestador.disponivel !== false && (!isAuthenticated || isTutor) && <button className="zoop-secondary-button zoop-profile-mensagem" type="button" onClick={abrirConversa}><MessageCircle /> Enviar mensagem</button>}
                {isTutor && favorito !== null && (
                  <button className={`zoop-secondary-button zoop-profile-favorito${favorito ? " is-active" : ""}`} type="button" aria-pressed={favorito} onClick={alternarFavorito}>
                    <Heart fill={favorito ? "currentColor" : "none"} /> {favorito ? "Nos favoritos" : "Favoritar"}
                  </button>
                )}
                <hr />
                <h3>Sobre</h3>
                <p>{prestador.descricao || "Profissional da rede Zoop."}</p>
                {services.length > 0 && <div className="zoop-profile-tags">{services.map((tag) => <span key={tag}>{tag} <b>{precoDoServico(prestador.precos, tag)}</b></span>)}</div>}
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
                      {review.resposta && <p className="zoop-review-resposta"><strong>Resposta de {name}</strong>{review.resposta}</p>}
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

          <aside className="zoop-panel zoop-booking-card zoop-reveal" id="agendar" ref={bookingRef}>
            <div className="zoop-panel__heading"><h2>Agendar atendimento</h2><CalendarDays /></div>
            {prestador.disponivel === false ? (
              <p className="zoop-indisponivel">Este profissional não está recebendo agendamentos no momento.</p>
            ) : (
              <>
                {services.length > 0 && (
                  <label>
                    <span>Serviço</span>
                    <select value={servico} onChange={(event) => pickServico(event.target.value)}>
                      <option value="">Escolha o serviço (opcional)</option>
                      {services.map((tag) => <option key={tag} value={tag}>{tag} — {precoDoServico(prestador.precos, tag)}</option>)}
                    </select>
                  </label>
                )}
                {porHora && precoEscolhido && (
                  <label>
                    <span>Duração</span>
                    <select value={duracaoPedida} onChange={(event) => { setDuracaoPedida(Number(event.target.value)); setTime(""); }}>
                      {DURACOES.map((minutos) => <option key={minutos} value={minutos}>{formatDuracao(minutos)} — {formatPreco(precoEscolhido.preco * minutos / 60)}</option>)}
                    </select>
                  </label>
                )}
                {horarioProprio && <p className="zoop-booking-hint">{servico} tem horário próprio: o calendário mostra só os dias e horários dele.</p>}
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
                        disabled={value < today || !diaDisponivel(value, agenda)}
                        onClick={() => pickDay(value)}
                        key={value.toISOString()}
                        aria-label={value.toLocaleDateString("pt-BR", { day: "numeric", month: "long" })}
                      >
                        {value.getDate()}
                      </button>
                    ) : <span key={`empty-${index}`} />)}
                  </div>
                </div>
                {(prestador.horarios?.length || prestador.diasBloqueados?.length) ? <p className="zoop-booking-hint">Os dias apagados estão fora do atendimento deste profissional.</p> : null}
                <fieldset>
                  <legend>{day ? `Horários em ${day.toLocaleDateString("pt-BR", { day: "2-digit", month: "long" })}` : "Escolha um dia para ver os horários"}</legend>
                  {day && (horarios.length ? (
                    <div className="zoop-time-grid">
                      {horarios.map((value) => {
                        const taken = isTaken(value, busy, duracao);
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
                <label className="zoop-booking-check"><input type="checkbox" checked={semanas > 1} onChange={(event) => setSemanas(event.target.checked ? 4 : 1)} /> Repetir toda semana</label>
                {semanas > 1 && (
                  <label className="zoop-booking-check">
                    <span>Por</span>
                    <select className="zoop-booking-input" value={semanas} onChange={(event) => setSemanas(Number(event.target.value))}>
                      {Array.from({ length: 11 }, (_, index) => index + 2).map((n) => <option key={n} value={n}>{n} semanas</option>)}
                    </select>
                    <span>no mesmo horário</span>
                  </label>
                )}
                <label className="zoop-booking-check"><input type="checkbox" checked={domiciliar} onChange={(event) => setDomiciliar(event.target.checked)} /> Atendimento domiciliar</label>
                {domiciliar && (
                  <div className="zoop-booking-map">
                    <MapaLocal value={ponto} onChange={(novo) => { setPonto(novo); setBookingError(""); }} endereco={endereco} onEndereco={setEndereco} center={prestador.latitude != null && prestador.longitude != null ? { lat: prestador.latitude, lng: prestador.longitude } : null} />
                  </div>
                )}
                {prestador.antecedenciaCancelamentoHoras ? <p className="zoop-booking-hint">Depois de confirmado, você pode cancelar ou remarcar pelo app {prazoDeCancelamento(prestador.antecedenciaCancelamentoHoras)} do horário.</p> : null}
                {bookingError && <p className="zoop-auth-error" role="alert">{bookingError}</p>}
                {isHydrated && isAuthenticated && !isTutor ? (
                  <p className="zoop-booking-hint">Entre com uma conta de tutor para agendar.</p>
                ) : (
                  <button className="zoop-primary-button" type="button" disabled={saving} onClick={confirmBooking}>
                    {!isAuthenticated ? "Entrar para agendar" : saving ? "Agendando..." : "Solicitar agendamento"} <ArrowRight />
                  </button>
                )}
                <small><ShieldCheck /> O profissional confirma o horário após a solicitação.</small>
              </>
            )}
          </aside>
        </div>
        {prestador.disponivel !== false && (!isAuthenticated || isTutor) && (
          <button
            className={`zoop-primary-button zoop-booking-jump ${bookingVisible ? "is-hidden" : ""}`}
            type="button"
            aria-hidden={bookingVisible}
            tabIndex={bookingVisible ? -1 : 0}
            onClick={() => bookingRef.current?.scrollIntoView({ block: "start" })}
          >
            <CalendarDays /> Agendar atendimento
          </button>
        )}
      </div>

      {confirmed && (
        <Modal onClose={() => setConfirmed(null)} className="zoop-success-modal" labelledBy="booking-success-title">
          <SuccessMark label="Solicitação enviada" />
          <span className="zoop-eyebrow">Tudo certo!</span>
          <h2 id="booking-success-title">Solicitação enviada</h2>
          <p>{servico ? `${servico} com ` : "Atendimento com "}{name} em {confirmed.toLocaleDateString("pt-BR", { day: "2-digit", month: "long" })}, às {confirmed.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })}{semanas > 1 ? `, toda semana por ${semanas} semanas` : ""}.</p>
          <div><PetAvatar size="md" name={selectedPet?.nome} photoUrl={selectedPet?.fotoUrl} /><span><strong>{selectedPet?.nome}</strong><small>Aguardando confirmação do profissional.</small></span></div>
          <Link className="zoop-primary-button" href="/tutor/agendamentos"><Check /> Ver meus agendamentos</Link>
        </Modal>
      )}
    </PublicShell>
  );
}
