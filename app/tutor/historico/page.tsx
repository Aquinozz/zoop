"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { Bath, CalendarDays, ChevronRight, MessageSquareText, RotateCcw, Star, Stethoscope, Trash2 } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { useAuth } from "@/lib/auth";
import { AnimatedNumber, EmptyState, ErrorState, IconBadge, LoadingState, Modal, PageIntro, StarRating, StatusPill, TiltCard } from "@/components/zoop/ui";
import { agendamentoService, reviewService } from "@/lib/services";
import { errorMessage, formatDateTime, formatPrestadorType, formatShortDate, parseBackendDate } from "@/lib/format";
import type { AgendamentoResponseDto, ReviewResponseDto } from "@/lib/types";

const RATING_LABELS = ["", "Ruim", "Regular", "Bom", "Muito bom", "Excelente"];

function iconFor(title?: string) {
  const value = title?.toLowerCase() ?? "";
  if (value.includes("banho") || value.includes("tosa")) return Bath;
  return Stethoscope;
}

export default function HistoryPage() {
  const notice = useZoopNotice();
  const { tutorId } = useAuth();
  const [records, setRecords] = useState<AgendamentoResponseDto[] | null>(null);
  const [reviews, setReviews] = useState<ReviewResponseDto[]>([]);
  const [error, setError] = useState(false);
  const [expanded, setExpanded] = useState<number | null>(null);
  const [petFilter, setPetFilter] = useState("");
  const [prestadorFilter, setPrestadorFilter] = useState("");
  const [yearFilter, setYearFilter] = useState("");
  const [reviewing, setReviewing] = useState<AgendamentoResponseDto | null>(null);
  const [removing, setRemoving] = useState<ReviewResponseDto | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    agendamentoService
      .listar()
      .then((list) => {
        setRecords(list.filter((item) => item.status === "FINALIZADO"));
        setError(false);
      })
      .catch(() => setError(true));
    reviewService.listar().then(setReviews).catch(() => setReviews([]));
  }, []);

  useEffect(load, [load]);

  const timeline = useMemo(
    () => [...(records ?? [])].sort((a, b) => parseBackendDate(b.dataHora).getTime() - parseBackendDate(a.dataHora).getTime()),
    [records],
  );

  const options = useMemo(() => ({
    pets: Array.from(new Map(timeline.map((item) => [item.pet.id, item.pet.nome])).entries()),
    prestadores: Array.from(new Map(timeline.map((item) => [item.prestador.id, item.prestador.nomePrestador])).entries()),
    years: Array.from(new Set(timeline.map((item) => parseBackendDate(item.dataHora).getFullYear()))),
  }), [timeline]);

  const filtered = useMemo(() => timeline.filter((item) =>
    (!petFilter || String(item.pet.id) === petFilter) &&
    (!prestadorFilter || String(item.prestador.id) === prestadorFilter) &&
    (!yearFilter || String(parseBackendDate(item.dataHora).getFullYear()) === yearFilter),
  ), [petFilter, prestadorFilter, timeline, yearFilter]);

  const reviewByAppointment = useMemo(
    () => new Map(reviews.filter((review) => review.agendamentoId != null).map((review) => [review.agendamentoId as number, review])),
    [reviews],
  );
  const pendingReviews = timeline.filter((item) => !reviewByAppointment.has(item.id)).length;
  const last = timeline[0];

  async function confirmRemove() {
    if (!removing) return;
    setBusy(true);
    try {
      await reviewService.remover(removing.id);
      notice("Avaliação excluída.");
      setRemoving(null);
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível excluir a avaliação."));
    } finally {
      setBusy(false);
    }
  }

  const hasFilters = petFilter || prestadorFilter || yearFilter;

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title="Histórico de"
        accent="cuidados"
        description="Todos os atendimentos concluídos, com a possibilidade de avaliar cada profissional."
      />

      <section className="zoop-metric-grid zoop-metric-grid--three zoop-reveal">
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Stethoscope /></IconBadge><div><span>Atendimentos concluídos</span><strong><AnimatedNumber value={timeline.length} /></strong></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarDays /></IconBadge><div><span>Último atendimento</span><strong className="zoop-metric-text">{last ? formatShortDate(last.dataHora) : "—"}</strong><small>{last ? `${last.pet.nome} · ${last.prestador.nomePrestador}` : "Nenhum registro"}</small></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Star /></IconBadge><div><span>Avaliações pendentes</span><strong><AnimatedNumber value={pendingReviews} /></strong><small>{reviews.length} {reviews.length === 1 ? "avaliação feita" : "avaliações feitas"}</small></div></TiltCard>
      </section>

      <div className="zoop-history-layout">
        <section className="zoop-panel zoop-history-timeline zoop-reveal">
          <div className="zoop-panel__heading"><div><span className="zoop-eyebrow">Registros</span><h2>Linha do tempo</h2></div><CalendarDays /></div>
          {error && <ErrorState message="Não foi possível carregar o histórico." onRetry={load} />}
          {!error && records === null && <LoadingState label="Carregando histórico..." />}
          {!error && records !== null && filtered.map((record) => {
            const date = parseBackendDate(record.dataHora);
            const Icon = iconFor(record.servico);
            const review = reviewByAppointment.get(record.id);
            const open = expanded === record.id;
            return (
              <article className={`zoop-history-record ${open ? "is-expanded" : ""}`} key={record.id}>
                <time><strong>{String(date.getDate()).padStart(2, "0")}</strong><span>{date.toLocaleDateString("pt-BR", { month: "short" }).toUpperCase().replace(".", "")}<br />{date.getFullYear()}</span></time>
                <div className="zoop-history-record__line"><i /></div>
                <IconBadge><Icon /></IconBadge>
                <div className="zoop-history-record__body">
                  <button type="button" onClick={() => setExpanded(open ? null : record.id)} aria-expanded={open}>
                    <span>
                      <strong>{record.servico || "Atendimento"} · {record.pet.nome}</strong>
                      <small>{record.prestador.nomePrestador} · {formatPrestadorType(record.prestador.type)}</small>
                    </span>
                    {review ? <StatusPill><Star /> {review.nota}/5</StatusPill> : <StatusPill tone="warning">Avaliar</StatusPill>}
                    <ChevronRight />
                  </button>
                  {open && (
                    <div className="zoop-history-record__details">
                      <p><CalendarDays /> {formatDateTime(record.dataHora)}{record.atendimentoDomiciliar ? " · atendimento domiciliar" : ""}</p>
                      {review ? (
                        <div className="zoop-history-review">
                          <StarRating value={review.nota} />
                          <p>{review.comentario || "Sem comentário."}</p>
                          {review.resposta && <p className="zoop-review-resposta"><strong>Resposta de {record.prestador.nomePrestador}</strong>{review.resposta}</p>}
                          <button className="zoop-text-button" type="button" onClick={() => setRemoving(review)}><Trash2 /> Excluir avaliação</button>
                        </div>
                      ) : (
                        <button className="zoop-primary-button" type="button" onClick={() => setReviewing(record)}><Star /> Avaliar atendimento</button>
                      )}
                      <Link className="zoop-secondary-button" href={`/profissionais/${record.prestador.id}?${new URLSearchParams({ pet: String(record.pet.id), ...(record.servico ? { servico: record.servico } : {}) })}#agendar`}><RotateCcw /> Agendar de novo</Link>
                      <Link className="zoop-text-button" href={`/profissionais/${record.prestador.id}`}>Ver perfil do profissional <ChevronRight /></Link>
                    </div>
                  )}
                </div>
              </article>
            );
          })}
          {!error && records !== null && !filtered.length && (
            <EmptyState
              title={hasFilters ? "Nenhum registro com esses filtros" : "Nenhum atendimento concluído"}
              description={hasFilters ? "Ajuste ou limpe os filtros." : "Quando um profissional finalizar um atendimento, ele aparecerá aqui."}
            />
          )}
        </section>

        <aside className="zoop-reveal">
          <div className="zoop-panel zoop-filter-panel">
            <h2>Filtros</h2>
            <label><span>Pet</span><select value={petFilter} onChange={(event) => setPetFilter(event.target.value)}><option value="">Todos os pets</option>{options.pets.map(([id, nome]) => <option key={id} value={id}>{nome}</option>)}</select></label>
            <label><span>Profissional</span><select value={prestadorFilter} onChange={(event) => setPrestadorFilter(event.target.value)}><option value="">Todos</option>{options.prestadores.map(([id, nome]) => <option key={id} value={id}>{nome}</option>)}</select></label>
            <label><span>Ano</span><select value={yearFilter} onChange={(event) => setYearFilter(event.target.value)}><option value="">Todos os anos</option>{options.years.map((year) => <option key={year} value={year}>{year}</option>)}</select></label>
            {hasFilters && <button className="zoop-secondary-button" type="button" onClick={() => { setPetFilter(""); setPrestadorFilter(""); setYearFilter(""); }}>Limpar filtros</button>}
          </div>
          <div className="zoop-panel zoop-documents-panel">
            <h2>Sua opinião importa</h2>
            <p className="zoop-panel-note"><MessageSquareText /> As avaliações ajudam outros tutores a escolher e compõem a nota média de cada profissional.</p>
          </div>
        </aside>
      </div>

      {reviewing && tutorId && (
        <ReviewModal
          appointment={reviewing}
          tutorId={tutorId}
          onClose={() => setReviewing(null)}
          onSaved={() => {
            setReviewing(null);
            notice("Obrigado! Sua avaliação foi publicada.");
            load();
          }}
        />
      )}

      {removing && (
        <Modal onClose={() => !busy && setRemoving(null)} labelledBy="remove-review-title">
          <span className="zoop-eyebrow">Excluir avaliação</span>
          <h2 id="remove-review-title">Excluir sua avaliação?</h2>
          <p className="zoop-modal__lead">A nota de {removing.prestadorNome} será recalculada sem ela.</p>
          <div className="zoop-modal-actions">
            <button className="zoop-secondary-button" type="button" onClick={() => setRemoving(null)} disabled={busy}>Voltar</button>
            <button className="zoop-danger-button" type="button" onClick={confirmRemove} disabled={busy}><Trash2 /> {busy ? "Excluindo..." : "Excluir"}</button>
          </div>
        </Modal>
      )}
    </div>
  );
}

function ReviewModal({
  appointment,
  tutorId,
  onClose,
  onSaved,
}: {
  appointment: AgendamentoResponseDto;
  tutorId: number;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [nota, setNota] = useState(0);
  const [comentario, setComentario] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!nota) {
      setError("Escolha uma nota de 1 a 5 estrelas.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await reviewService.criar({
        tutorId,
        prestadorId: appointment.prestador.id,
        agendamentoId: appointment.id,
        nota,
        comentario: comentario.trim() || undefined,
      });
      onSaved();
    } catch (err) {
      setError(errorMessage(err, "Não foi possível enviar a avaliação."));
      setSaving(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="review-title">
      <span className="zoop-eyebrow">Avaliar atendimento</span>
      <h2 id="review-title">Como foi com {appointment.prestador.nomePrestador}?</h2>
      <p className="zoop-modal__lead">{appointment.servico || "Atendimento"} de {appointment.pet.nome} em {formatDateTime(appointment.dataHora)}.</p>
      <form onSubmit={submit}>
        <div className="zoop-rating-input" role="radiogroup" aria-label="Nota">
          {[1, 2, 3, 4, 5].map((value) => (
            <button type="button" role="radio" aria-checked={nota === value} aria-label={`${value} ${value === 1 ? "estrela" : "estrelas"} — ${RATING_LABELS[value]}`} className={value <= nota ? "is-active" : ""} onClick={() => setNota(value)} key={value}>
              <Star fill="currentColor" />
            </button>
          ))}
          <span className="zoop-rating-input__label">{RATING_LABELS[nota]}</span>
        </div>
        <div className="zoop-form-grid">
          <label className="is-wide"><span>Comentário (opcional)</span><textarea value={comentario} onChange={(event) => setComentario(event.target.value)} maxLength={500} placeholder="Conte como foi o atendimento" /></label>
          {error && <p className="zoop-auth-error is-wide" role="alert">{error}</p>}
          <div className="zoop-modal-actions is-wide">
            <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
            <button className="zoop-primary-button" type="submit" disabled={saving}>{saving ? "Enviando..." : "Publicar avaliação"}</button>
          </div>
        </div>
      </form>
    </Modal>
  );
}
