"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { CalendarDays, Check, CheckCheck, ChevronLeft, ChevronRight, Home, MapPin, MessageCircle, Stethoscope, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { MapaLocal } from "@/components/zoop/map";
import { EmptyState, ErrorState, LoadingState, Modal, PageIntro, PersonAvatar, PetAvatar, StatusPill } from "@/components/zoop/ui";
import { isoDay } from "@/lib/agenda";
import { agendamentoService, chatService } from "@/lib/services";
import { anos, errorMessage, formatDateTime, formatTime, initialsOf, parseBackendDate, sameDay, statusLabel, statusTone } from "@/lib/format";
import type { AgendamentoResponseDto, AppointmentStatus } from "@/lib/types";

const FIRST_HOUR = 7;
const LAST_HOUR = 20;
const hours = Array.from({ length: LAST_HOUR - FIRST_HOUR + 1 }, (_, index) => `${String(FIRST_HOUR + index).padStart(2, "0")}:00`);
const dayNames = ["Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"];
const tones: Record<AppointmentStatus, string> = { AGENDADO: "gold", CONFIRMADO: "green", FINALIZADO: "purple", CANCELADO: "gold" };

/** Transições permitidas ao profissional (espelha a máquina de estados do backend). */
const actionsFor: Record<AppointmentStatus, { status: AppointmentStatus; label: string; message: string }[]> = {
  AGENDADO: [
    { status: "CONFIRMADO", label: "Confirmar", message: "Atendimento confirmado." },
    { status: "CANCELADO", label: "Recusar", message: "Solicitação recusada." },
  ],
  CONFIRMADO: [
    { status: "FINALIZADO", label: "Finalizar", message: "Atendimento finalizado." },
    { status: "CANCELADO", label: "Cancelar", message: "Atendimento cancelado." },
  ],
  FINALIZADO: [],
  CANCELADO: [],
};

function mondayOf(date: Date) {
  const monday = new Date(date);
  monday.setHours(0, 0, 0, 0);
  monday.setDate(date.getDate() - ((date.getDay() + 6) % 7));
  return monday;
}

export default function ProfessionalAgenda() {
  const notice = useZoopNotice();
  const router = useRouter();
  const [appointments, setAppointments] = useState<AgendamentoResponseDto[] | null>(null);
  const [error, setError] = useState(false);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [today] = useState(() => new Date());
  const [weekStart, setWeekStart] = useState(() => mondayOf(new Date()));
  const [showCancelled, setShowCancelled] = useState(false);
  const [mobileDay, setMobileDay] = useState(() => (new Date().getDay() + 6) % 7);
  const [pending, setPending] = useState<{ item: AgendamentoResponseDto; status: AppointmentStatus; label: string; message: string } | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    // Só a semana exibida é pedida ao servidor.
    const fim = new Date(weekStart);
    fim.setDate(weekStart.getDate() + 6);
    agendamentoService
      .listar({ de: isoDay(weekStart), ate: isoDay(fim) })
      .then((data) => { setAppointments(data); setError(false); })
      .catch(() => setError(true));
  }, [weekStart]);

  useEffect(load, [load]);

  const weekDays = useMemo(() => dayNames.map((name, index) => {
    const date = new Date(weekStart);
    date.setDate(weekStart.getDate() + index);
    return { name, date };
  }), [weekStart]);

  const weekEnd = weekDays[6].date;

  const weekAppointments = useMemo(() => {
    const end = new Date(weekEnd);
    end.setHours(23, 59, 59, 999);
    return (appointments ?? [])
      .filter((item) => {
        const date = parseBackendDate(item.dataHora);
        return date >= weekStart && date <= end && (showCancelled || item.status !== "CANCELADO");
      })
      .sort((a, b) => parseBackendDate(a.dataHora).getTime() - parseBackendDate(b.dataHora).getTime() || a.id - b.id);
  }, [appointments, showCancelled, weekEnd, weekStart]);

  const events = useMemo(() => weekAppointments.map((item) => {
    const date = parseBackendDate(item.dataHora);
    const column = (date.getDay() + 6) % 7;
    const row = Math.max(0, Math.min(hours.length - 1, date.getHours() - FIRST_HOUR));
    return { item, column, row };
  }), [weekAppointments]);

  const slots = useMemo(() => {
    const groups = new Map<string, typeof events>();
    for (const event of events) {
      const key = `${event.column}-${event.row}`;
      groups.set(key, [...(groups.get(key) ?? []), event]);
    }
    return [...groups.values()];
  }, [events]);

  const selected = useMemo(
    () => weekAppointments.find((item) => item.id === selectedId) ?? weekAppointments[0] ?? null,
    [selectedId, weekAppointments],
  );

  function shiftWeek(delta: number) {
    setWeekStart((current) => {
      const next = new Date(current);
      next.setDate(current.getDate() + delta * 7);
      return next;
    });
    setSelectedId(null);
    setAppointments(null);
  }

  async function applyStatus() {
    if (!pending) return;
    setBusy(true);
    try {
      await agendamentoService.atualizarStatus(pending.item.id, pending.status);
      notice(pending.message);
      setPending(null);
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível atualizar o atendimento."));
    } finally {
      setBusy(false);
    }
  }

  const isCurrentWeek = sameDay(weekStart, mondayOf(today));

  async function conversarCom(tutorId: number) {
    try {
      const conversa = await chatService.iniciarComTutor(tutorId);
      router.push(`/mensagens?c=${conversa.id}`);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível abrir a conversa."));
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title="Minha agenda"
        description="Visualize a semana, confirme solicitações e finalize atendimentos."
      />
      <div className="zoop-agenda-toolbar zoop-reveal">
        <button type="button" aria-label="Semana anterior" onClick={() => shiftWeek(-1)}><ChevronLeft /></button>
        <strong>{weekStart.toLocaleDateString("pt-BR")} — {weekEnd.toLocaleDateString("pt-BR")}</strong>
        <button type="button" aria-label="Próxima semana" onClick={() => shiftWeek(1)}><ChevronRight /></button>
        <button className="zoop-secondary-button" type="button" onClick={() => { setWeekStart(mondayOf(new Date())); setSelectedId(null); setAppointments(null); }} disabled={isCurrentWeek}>Hoje</button>
        <label className="zoop-agenda-toggle"><input type="checkbox" checked={showCancelled} onChange={(event) => setShowCancelled(event.target.checked)} /> Mostrar cancelados</label>
      </div>

      <div className="zoop-agenda-days zoop-reveal" role="tablist" aria-label="Dia da semana">
        {weekDays.map(({ name, date }, index) => (
          <button
            type="button"
            role="tab"
            aria-selected={mobileDay === index}
            className={`${mobileDay === index ? "is-active" : ""} ${sameDay(date, today) ? "is-today" : ""}`.trim()}
            onClick={() => setMobileDay(index)}
            key={name}
          >
            <span>{name.slice(0, 3)}</span>
            <strong>{date.getDate()}</strong>
            {events.some((event) => event.column === index) && <i aria-label="Tem atendimentos" />}
          </button>
        ))}
      </div>

      <div className="zoop-agenda-layout">
        <section className="zoop-panel zoop-week-calendar zoop-reveal" data-day={mobileDay}>
          {error ? (
            <ErrorState message="Não foi possível carregar a agenda." onRetry={load} />
          ) : appointments === null ? (
            <LoadingState label="Carregando agenda..." />
          ) : (
            <div className="zoop-week-calendar__scroll">
              <div className="zoop-week-calendar__header">
                <span />
                {weekDays.map(({ name, date }, index) => (
                  <div className={sameDay(date, today) ? "is-today" : ""} data-col={index} key={name}>
                    <strong>{name}</strong>
                    <small>{date.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })}</small>
                  </div>
                ))}
              </div>
              <div className="zoop-week-calendar__body">
                <div className="zoop-week-calendar__times">{hours.map((hour) => <span key={hour}>{hour}</span>)}</div>
                <div className="zoop-week-calendar__grid">{weekDays.flatMap(({ name }, index) => hours.map((hour) => <span data-col={index} key={`${name}-${hour}`} />))}</div>
                {slots.map((group) => (
                  <div
                    className="zoop-agenda-slot"
                    data-col={group[0].column}
                    data-count={group.length}
                    style={{ gridColumn: group[0].column + 2, gridRow: `${group[0].row + 1} / span 1` }}
                    key={`${group[0].column}-${group[0].row}`}
                  >
                    {group.map(({ item }) => (
                      <button
                        type="button"
                        className={`zoop-agenda-event zoop-agenda-event--${tones[item.status]} ${item.status === "CANCELADO" ? "is-cancelled" : ""} ${selected?.id === item.id ? "is-selected" : ""}`}
                        onClick={() => setSelectedId(item.id)}
                        key={item.id}
                        title={`${formatTime(item.dataHora)} · ${item.servico || "Atendimento"} · ${item.pet.nome} (tutor(a): ${item.tutor.nome})`}
                      >
                        <span>{formatTime(item.dataHora)}</span><strong>{item.servico || "Atendimento"}</strong><small>{item.pet.nome} · {item.tutor.nome}</small>
                      </button>
                    ))}
                  </div>
                ))}
                {!events.length && <div className="zoop-agenda-empty">Nenhum atendimento nesta semana.</div>}
              </div>
            </div>
          )}
        </section>

        <aside className="zoop-panel zoop-appointment-detail zoop-reveal">
          <div className="zoop-panel__heading"><h2>Detalhes do atendimento</h2><CalendarDays /></div>
          {selected ? (
            <>
              <div className="zoop-appointment-detail__pet"><PetAvatar size="lg" name={selected.pet.nome} photoUrl={selected.pet.fotoUrl} /><div><h3>{selected.pet.nome}</h3><p>{selected.pet.especie} • {selected.pet.raca} • {anos(selected.pet.idade)}</p></div></div>
              <div className="zoop-detail-list">
                <p><PersonAvatar initials={initialsOf(selected.tutor.nome)} name={selected.tutor.nome} tone="rose" size="sm" photoUrl={selected.tutor.fotoUrl} /><span><strong>Tutor(a): {selected.tutor.nome}</strong><small>{selected.tutor.email}</small></span></p>
                <p><Stethoscope /><span><strong>{selected.servico || "Atendimento"}</strong><small>{formatDateTime(selected.dataHora)}</small></span></p>
                <p>
                  {selected.atendimentoDomiciliar ? <Home /> : <MapPin />}
                  <span>
                    <strong>{selected.atendimentoDomiciliar ? selected.enderecoAtendimento || "Endereço não informado" : "No seu endereço de atendimento"}</strong>
                    <small>{selected.atendimentoDomiciliar ? "Atendimento domiciliar" : "Atendimento presencial"}</small>
                  </span>
                </p>
                {selected.atendimentoDomiciliar && selected.latitudeAtendimento != null && selected.longitudeAtendimento != null && (
                  <div className="zoop-booking-map">
                    <MapaLocal value={{ lat: selected.latitudeAtendimento, lng: selected.longitudeAtendimento }} />
                    <a className="zoop-text-button" href={`https://www.google.com/maps/dir/?api=1&destination=${selected.latitudeAtendimento},${selected.longitudeAtendimento}`} target="_blank" rel="noreferrer"><MapPin /> Abrir rota no Google Maps</a>
                  </div>
                )}
              </div>
              <StatusPill tone={statusTone(selected.status)}>{statusLabel(selected.status)}</StatusPill>
              <button className="zoop-text-button zoop-agenda-conversar" type="button" onClick={() => conversarCom(selected.tutor.id)}><MessageCircle /> Conversar com {selected.tutor.nome}</button>
              {actionsFor[selected.status].length > 0 ? (
                <div className="zoop-split-actions">
                  {actionsFor[selected.status].map((action) => (
                    <button
                      className={action.status === "CANCELADO" ? "zoop-danger-button" : "zoop-primary-button"}
                      type="button"
                      onClick={() => setPending({ item: selected, ...action })}
                      key={action.status}
                    >
                      {action.status === "CANCELADO" ? <X /> : action.status === "FINALIZADO" ? <CheckCheck /> : <Check />} {action.label}
                    </button>
                  ))}
                </div>
              ) : (
                <p className="zoop-booking-hint">{selected.status === "FINALIZADO" ? "Atendimento concluído. O tutor já pode avaliá-lo." : "Este atendimento foi cancelado."}</p>
              )}
            </>
          ) : (
            <EmptyState title="Semana livre" description="Selecione outra semana ou aguarde novas solicitações." />
          )}
        </aside>
      </div>

      {pending && (
        <Modal onClose={() => !busy && setPending(null)} labelledBy="status-title">
          <span className="zoop-eyebrow">{pending.label}</span>
          <h2 id="status-title">{pending.label} atendimento?</h2>
          <p className="zoop-modal__lead">{pending.item.servico || "Atendimento"} de {pending.item.pet.nome} ({pending.item.tutor.nome}) em {formatDateTime(pending.item.dataHora)}.</p>
          <div className="zoop-modal-actions">
            <button className="zoop-secondary-button" type="button" onClick={() => setPending(null)} disabled={busy}>Voltar</button>
            <button className={pending.status === "CANCELADO" ? "zoop-danger-button" : "zoop-primary-button"} type="button" onClick={applyStatus} disabled={busy}>{busy ? "Salvando..." : pending.label}</button>
          </div>
        </Modal>
      )}
    </div>
  );
}
