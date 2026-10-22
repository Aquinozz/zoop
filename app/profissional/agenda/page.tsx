"use client";

import { useCallback, useEffect, useMemo, useState, useSyncExternalStore, type CSSProperties } from "react";
import { useRouter } from "next/navigation";
import { CalendarClock, CalendarDays, Check, CheckCheck, ChevronLeft, ChevronRight, Home, MapPin, MessageCircle, Stethoscope, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { MapaLocal } from "@/components/zoop/map";
import { EmptyState, ErrorState, LoadingState, Modal, PageIntro, PersonAvatar, PetAvatar, StatusPill } from "@/components/zoop/ui";
import { isTaken, isoDay, slotsFor } from "@/lib/agenda";
import { agendamentoService, chatService, prestadorService } from "@/lib/services";
import { anos, errorMessage, formatDateTime, formatTime, initialsOf, parseBackendDate, sameDay, statusLabel, statusTone, toBackendDateTime, tomDoAgendamento } from "@/lib/format";
import type { AgendamentoResponseDto, AppointmentStatus, PrestadorResponseDto } from "@/lib/types";

const FIRST_HOUR = 7;
const LAST_HOUR = 20;
const hours = Array.from({ length: LAST_HOUR - FIRST_HOUR + 1 }, (_, index) => `${String(FIRST_HOUR + index).padStart(2, "0")}:00`);
const dayNames = ["Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"];

/** No celular a agenda mostra um dia por vez (mesmo ponto de quebra do CSS). */
const CELULAR = "(max-width: 700px)";
function useCelular() {
  return useSyncExternalStore(
    (avisar) => {
      const consulta = window.matchMedia(CELULAR);
      consulta.addEventListener("change", avisar);
      return () => consulta.removeEventListener("change", avisar);
    },
    () => window.matchMedia(CELULAR).matches,
    () => false,
  );
}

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

/** Ainda pode mudar de horário (pedido ou confirmado). */
const emAberto = (item: AgendamentoResponseDto) => item.status === "AGENDADO" || item.status === "CONFIRMADO";

const hhmm = (date: Date) => `${String(date.getHours()).padStart(2, "0")}:${String(date.getMinutes()).padStart(2, "0")}`;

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
  const [mostrarVazios, setMostrarVazios] = useState(false);
  const [mobileDay, setMobileDay] = useState(() => (new Date().getDay() + 6) % 7);
  const [pending, setPending] = useState<{ item: AgendamentoResponseDto; status: AppointmentStatus; label: string; message: string } | null>(null);
  const [proposing, setProposing] = useState<AgendamentoResponseDto | null>(null);
  const [busy, setBusy] = useState(false);
  // Relógio da tela (atualiza a cada 30 s): o "Finalizar" só libera quando chega o horário do atendimento, igual ao backend.
  const [agora, setAgora] = useState(() => Date.now());
  useEffect(() => {
    const timer = window.setInterval(() => setAgora(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);
  const antesDoHorario = (item: AgendamentoResponseDto) => parseBackendDate(item.dataHora).getTime() > agora;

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

  // Agenda compacta: a grade mostra só as horas com atendimento. No celular conta o dia aberto; no tablet e no
  // computador, a semana, e no computador as horas crescem para ocupar o painel ao lado dos detalhes.
  // "Mostrar horários vazios" volta para o dia inteiro (7h às 20h).
  const celular = useCelular();
  const eventosVisiveis = useMemo(
    () => (celular ? events.filter((event) => event.column === mobileDay) : events),
    [celular, events, mobileDay],
  );
  const compacta = !mostrarVazios && eventosVisiveis.length > 0;
  const linhas = useMemo(
    () => (compacta ? [...new Set(eventosVisiveis.map((event) => event.row))].sort((a, b) => a - b) : hours.map((_, linha) => linha)),
    [compacta, eventosVisiveis],
  );
  const atendimentosPorDia = useMemo(
    () => weekDays.map((_, indice) => events.filter((event) => event.column === indice).length),
    [events, weekDays],
  );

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
        <label className="zoop-agenda-toggle"><input type="checkbox" checked={mostrarVazios} onChange={(event) => setMostrarVazios(event.target.checked)} /> Mostrar horários vazios</label>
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
        <section className={`zoop-panel zoop-week-calendar ${compacta ? "zoop-week-calendar--compacta" : ""} zoop-reveal`} data-day={mobileDay}>
          {error ? (
            <ErrorState message="Não foi possível carregar a agenda." onRetry={load} />
          ) : appointments === null ? (
            <LoadingState label="Carregando agenda..." />
          ) : (
            <div className="zoop-week-calendar__scroll">
              <div className="zoop-week-calendar__header">
                <span />
                {weekDays.map(({ name, date }, index) => (
                  <div className={`${sameDay(date, today) ? "is-today" : ""} ${atendimentosPorDia[index] ? "tem-atendimento" : "sem-atendimento"}`.trim()} data-col={index} key={name}>
                    <strong>{name}</strong>
                    <small>{date.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })}</small>
                    {atendimentosPorDia[index] > 0 && (
                      <span className="zoop-week-calendar__contagem" aria-label={`${atendimentosPorDia[index]} ${atendimentosPorDia[index] === 1 ? "atendimento" : "atendimentos"}`}>{atendimentosPorDia[index]}</span>
                    )}
                  </div>
                ))}
              </div>
              <div className="zoop-week-calendar__body" style={{ "--linhas": linhas.length } as CSSProperties}>
                <div className="zoop-week-calendar__times">{linhas.map((linha) => <span key={linha}>{hours[linha]}</span>)}</div>
                <div className="zoop-week-calendar__grid">
                  {linhas.flatMap((linha) => weekDays.map(({ name }, index) => <span data-col={index} key={`${name}-${linha}`} />))}
                </div>
                {slots.map((group) => (
                  <div
                    className="zoop-agenda-slot"
                    data-col={group[0].column}
                    data-count={group.length}
                    style={{ gridColumn: group[0].column + 2, gridRow: `${linhas.indexOf(group[0].row) + 1} / span 1` }}
                    key={`${group[0].column}-${group[0].row}`}
                  >
                    {group.map(({ item }) => (
                      <button
                        type="button"
                        className={`zoop-agenda-event zoop-agenda-event--${tomDoAgendamento(item)} ${item.status === "CANCELADO" ? "is-cancelled" : ""} ${selected?.id === item.id ? "is-selected" : ""} ${emAberto(item) && item.dataHoraProposta ? "has-proposta" : ""}`}
                        onClick={() => setSelectedId(item.id)}
                        data-status={item.status}
                        key={item.id}
                        title={`${formatTime(item.dataHora)} · ${item.servico || "Atendimento"} · ${item.pet.nome} (tutor(a): ${item.tutor.nome})${emAberto(item) && item.dataHoraProposta ? " · novo horário proposto" : ""}`}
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
              {emAberto(selected) && selected.dataHoraProposta && (
                <div className="zoop-proposta">
                  <CalendarClock />
                  <p>
                    <strong>Aguardando {selected.tutor.nome} responder</strong>
                    <span>Você propôs {formatDateTime(selected.dataHoraProposta)}. Até lá vale o horário atual.</span>
                    {selected.motivoProposta && <span>Motivo: “{selected.motivoProposta}”</span>}
                  </p>
                </div>
              )}
              <button className="zoop-text-button zoop-agenda-conversar" type="button" onClick={() => conversarCom(selected.tutor.id)}><MessageCircle /> Conversar com {selected.tutor.nome}</button>
              {actionsFor[selected.status].length > 0 ? (
                <div className="zoop-split-actions">
                  {actionsFor[selected.status].map((action) => {
                    const cedo = action.status === "FINALIZADO" && antesDoHorario(selected);
                    return (
                      <button
                        className={action.status === "CANCELADO" ? "zoop-danger-button" : "zoop-primary-button"}
                        type="button"
                        onClick={() => setPending({ item: selected, ...action })}
                        disabled={cedo}
                        aria-describedby={cedo ? "finalizar-hint" : undefined}
                        key={action.status}
                      >
                        {action.status === "CANCELADO" ? <X /> : action.status === "FINALIZADO" ? <CheckCheck /> : <Check />} {action.label}
                      </button>
                    );
                  })}
                </div>
              ) : (
                <p className="zoop-booking-hint">{selected.status === "FINALIZADO" ? "Atendimento concluído. O tutor já pode avaliá-lo." : "Este atendimento foi cancelado."}</p>
              )}
              {selected.status === "CONFIRMADO" && antesDoHorario(selected) && (
                <p className="zoop-booking-hint zoop-finalizar-hint" id="finalizar-hint">Finalizar fica disponível a partir de {formatDateTime(selected.dataHora)}.</p>
              )}
              {emAberto(selected) && (
                <button className="zoop-secondary-button zoop-propor" type="button" onClick={() => setProposing(selected)}>
                  <CalendarClock /> {selected.dataHoraProposta ? "Alterar o horário proposto" : "Propor outro horário"}
                </button>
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

      {proposing && (
        <ProposeModal
          appointment={proposing}
          onClose={() => setProposing(null)}
          onSent={() => {
            setProposing(null);
            notice("Novo horário enviado. O tutor vai receber um aviso para responder.");
            load();
          }}
        />
      )}
    </div>
  );
}

/** O profissional escolhe outro horário livre do próprio expediente; o tutor aceita ou escolhe outro. */
function ProposeModal({
  appointment,
  onClose,
  onSent,
}: {
  appointment: AgendamentoResponseDto;
  onClose: () => void;
  onSent: () => void;
}) {
  const atual = parseBackendDate(appointment.dataHora);
  const anterior = appointment.dataHoraProposta ? parseBackendDate(appointment.dataHoraProposta) : null;
  const [date, setDate] = useState(() => isoDay(anterior ?? atual));
  const [time, setTime] = useState("");
  const [motivo, setMotivo] = useState(appointment.motivoProposta ?? "");
  // A semana e as datas bloqueadas só vêm no perfil individual do profissional.
  const [agenda, setAgenda] = useState<PrestadorResponseDto>(appointment.prestador);
  const [ocupados, setOcupados] = useState<{ dia: string; lista: string[] }>({ dia: "", lista: [] });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [minDate] = useState(() => isoDay(new Date()));

  useEffect(() => {
    let cancelado = false;
    prestadorService.buscarPorId(appointment.prestador.id).then((dados) => { if (!cancelado) setAgenda(dados); }).catch(() => undefined);
    return () => {
      cancelado = true;
    };
  }, [appointment.prestador.id]);

  useEffect(() => {
    if (!date) return;
    let cancelado = false;
    prestadorService.horariosOcupados(appointment.prestador.id, date)
      .then((lista) => { if (!cancelado) setOcupados({ dia: date, lista }); })
      .catch(() => { if (!cancelado) setOcupados({ dia: date, lista: [] }); });
    return () => {
      cancelado = true;
    };
  }, [appointment.prestador.id, date]);

  const [ano, mes, dia] = date.split("-").map(Number);
  const slots = date ? slotsFor(new Date(ano, mes - 1, dia), agenda) : [];
  const horaAtual = isoDay(atual) === date ? hhmm(atual) : null;
  // A proposta anterior deste mesmo atendimento pode ser trocada, então não conta como ocupada.
  const outros = (ocupados.dia === date ? ocupados.lista : []).filter((hora) => !(anterior && isoDay(anterior) === date && hora === hhmm(anterior)));
  const horaValida = slots.includes(time) && time !== horaAtual && !isTaken(time, outros);

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    if (!horaValida) {
      setError(slots.length ? "Escolha um dos horários disponíveis." : "Você não atende nesse dia. Escolha outra data.");
      return;
    }
    const [hours, minutes] = time.split(":").map(Number);
    setSaving(true);
    try {
      await agendamentoService.proporHorario(appointment.id, {
        dataHora: toBackendDateTime(new Date(ano, mes - 1, dia, hours, minutes)),
        motivo: motivo.trim() || undefined,
      });
      onSent();
    } catch (err) {
      setError(errorMessage(err, "Não foi possível enviar o novo horário."));
      setSaving(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="propose-title">
      <span className="zoop-eyebrow">Propor outro horário</span>
      <h2 id="propose-title">{appointment.servico || "Atendimento"} de {appointment.pet.nome}</h2>
      <p className="zoop-modal__lead">
        Marcado para {formatDateTime(appointment.dataHora)}. {appointment.tutor.nome} vai poder aceitar o novo horário ou escolher outro. Até lá, o horário atual continua valendo.
      </p>
      <form className="zoop-form-grid" onSubmit={submit}>
        <label><span>Data</span><input type="date" min={minDate} value={date} onChange={(event) => { setDate(event.target.value); setTime(""); }} required /></label>
        <label>
          <span>Horário</span>
          <select value={horaValida ? time : ""} onChange={(event) => setTime(event.target.value)} disabled={slots.length === 0} required>
            <option value="" disabled>{slots.length ? "Escolha um horário" : "Sem horários nesse dia"}</option>
            {slots.map((hora) => {
              const ehAtual = hora === horaAtual;
              const ocupado = ehAtual || isTaken(hora, outros);
              return <option key={hora} value={hora} disabled={ocupado}>{hora}{ehAtual ? " (horário atual)" : ocupado ? " (ocupado)" : ""}</option>;
            })}
          </select>
        </label>
        {date && slots.length === 0 && <p className="zoop-booking-hint is-wide">Você não atende nesse dia. Escolha outra data.</p>}
        <label className="is-wide"><span>Motivo (opcional)</span><textarea value={motivo} onChange={(event) => setMotivo(event.target.value)} maxLength={300} rows={3} placeholder="Ex.: tive um imprevisto neste horário." /></label>
        {error && <p className="zoop-auth-error is-wide" role="alert">{error}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={saving}>{saving ? "Enviando..." : "Enviar novo horário"}</button>
        </div>
      </form>
    </Modal>
  );
}
