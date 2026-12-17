"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { CalendarClock, CalendarDays, CalendarPlus, Check, ChevronLeft, ChevronRight, Home, MapPin, Pencil, Plus, Stethoscope, Trash2, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { MapaLocal, type Ponto } from "@/components/zoop/map";
import { EmptyState, ErrorState, LoadingState, Modal, PageIntro, PetAvatar, StatusPill } from "@/components/zoop/ui";
import { agendaDoServico, cobre, isTaken, SLOT_MINUTES, slotsFor } from "@/lib/agenda";
import { agendamentoService, petService, prestadorService } from "@/lib/services";
import {
  capitalize,
  errorMessage,
  formatDateTime,
  foraDoPrazo,
  formatPrestadorType,
  parseBackendDate,
  prazoDeCancelamento,
  placeOf,
  sameDay,
  servicoEDuracao,
  statusLabel,
  temPropostaAberta,
  toBackendDateTime,
  tomDoAgendamento,
} from "@/lib/format";
import type { AgendamentoResponseDto, PetResponseDto, PrestadorResponseDto, PrestadorResumo } from "@/lib/types";
import { baixarNaAgenda } from "@/lib/ics";

type Tab = "Próximos" | "Concluídos" | "Cancelados";

const WEEKDAYS = ["DOM", "SEG", "TER", "QUA", "QUI", "SEX", "SÁB"];
const pad = (value: number) => String(value).padStart(2, "0");

function isOpen(item: AgendamentoResponseDto) {
  return item.status === "AGENDADO" || item.status === "CONFIRMADO";
}

/** Pode cancelar ou remarcar pelo app: em aberto e, se confirmado, ainda dentro do prazo do profissional. */
function podeMudar(item: AgendamentoResponseDto) {
  return isOpen(item) && !foraDoPrazo(item);
}

/** Horário que o profissional propôs e ainda espera a resposta do tutor. */
function propostaDe(item: AgendamentoResponseDto) {
  return isOpen(item) ? item.dataHoraProposta ?? null : null;
}

/** Sinal do dia no calendário (mesmas cores dos cartões), do mais urgente para o mais tranquilo. */
type SinalDoDia = "pendente" | "confirmado" | "concluido";
const SINAIS: { id: SinalDoDia; rotulo: string }[] = [
  { id: "pendente", rotulo: "Aguardando confirmação ou novo horário" },
  { id: "confirmado", rotulo: "Confirmado" },
  { id: "concluido", rotulo: "Concluído" },
];

/** Ordem em que a legenda aparece (a lista acima é a prioridade da bolinha do dia, do mais urgente). */
const ORDEM_DA_LEGENDA: SinalDoDia[] = ["concluido", "confirmado", "pendente"];

function sinalDe(item: AgendamentoResponseDto): SinalDoDia | null {
  if (item.status === "FINALIZADO") return "concluido";
  if (!isOpen(item)) return null;
  return item.status === "AGENDADO" || propostaDe(item) ? "pendente" : "confirmado";
}

export default function AppointmentsPage() {
  const notice = useZoopNotice();
  const [tab, setTab] = useState<Tab>("Próximos");
  const [appointments, setAppointments] = useState<AgendamentoResponseDto[] | null>(null);
  const [pets, setPets] = useState<PetResponseDto[]>([]);
  const [error, setError] = useState(false);
  const [month, setMonth] = useState(() => {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), 1);
  });
  const [dayFilter, setDayFilter] = useState<Date | null>(null);
  const [details, setDetails] = useState<AgendamentoResponseDto | null>(null);
  const [editing, setEditing] = useState<AgendamentoResponseDto | null>(null);
  const [confirming, setConfirming] = useState<{ type: "cancelar" | "excluir"; item: AgendamentoResponseDto; serie?: boolean } | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    agendamentoService.listar().then((data) => { setAppointments(data); setError(false); }).catch(() => setError(true));
  }, []);

  useEffect(() => {
    load();
    petService.listar().then(setPets).catch(() => setPets([]));
  }, [load]);

  const sorted = useMemo(
    () => [...(appointments ?? [])].sort((a, b) => parseBackendDate(a.dataHora).getTime() - parseBackendDate(b.dataHora).getTime()),
    [appointments],
  );

  const visible = useMemo(() => {
    const byTab = sorted.filter((item) => {
      if (tab === "Próximos") return isOpen(item);
      if (tab === "Concluídos") return item.status === "FINALIZADO";
      return item.status === "CANCELADO";
    });
    const byDay = dayFilter ? byTab.filter((item) => sameDay(parseBackendDate(item.dataHora), dayFilter)) : byTab;
    return tab === "Próximos" ? byDay : [...byDay].reverse();
  }, [dayFilter, sorted, tab]);

  const monthAppointments = useMemo(
    () => sorted.filter((item) => {
      const date = parseBackendDate(item.dataHora);
      return item.status !== "CANCELADO" && date.getMonth() === month.getMonth() && date.getFullYear() === month.getFullYear();
    }),
    [month, sorted],
  );

  // Sinal de cada dia do mês: o mais urgente entre os atendimentos daquele dia (aguardando, confirmado, concluído).
  const sinaisDoMes = useMemo(() => {
    const ordem = SINAIS.map((sinal) => sinal.id);
    const porDia = new Map<number, SinalDoDia>();
    for (const item of monthAppointments) {
      const sinal = sinalDe(item);
      if (!sinal) continue;
      const dia = parseBackendDate(item.dataHora).getDate();
      const atual = porDia.get(dia);
      if (!atual || ordem.indexOf(sinal) < ordem.indexOf(atual)) porDia.set(dia, sinal);
    }
    return porDia;
  }, [monthAppointments]);

  const calendar = useMemo(() => {
    const total = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate();
    return [
      ...Array.from({ length: month.getDay() }, () => null),
      ...Array.from({ length: total }, (_, index) => new Date(month.getFullYear(), month.getMonth(), index + 1)),
    ];
  }, [month]);

  const nextOpen = sorted.find((item) => isOpen(item));

  function shiftMonth(delta: number) {
    setMonth((current) => new Date(current.getFullYear(), current.getMonth() + delta, 1));
    setDayFilter(null);
  }

  function selectDay(date: Date) {
    if (dayFilter && sameDay(dayFilter, date)) {
      setDayFilter(null);
      return;
    }
    setDayFilter(date);
    const hit = sorted.find((item) => sameDay(parseBackendDate(item.dataHora), date));
    if (hit) setTab(isOpen(hit) ? "Próximos" : hit.status === "FINALIZADO" ? "Concluídos" : "Cancelados");
  }

  async function runConfirmed() {
    if (!confirming) return;
    const { type, item, serie } = confirming;
    setBusy(true);
    try {
      if (type === "cancelar") {
        await agendamentoService.atualizarStatus(item.id, "CANCELADO", serie);
        notice(serie ? "Agendamentos da série cancelados." : "Agendamento cancelado.");
      } else {
        await agendamentoService.remover(item.id);
        notice("Agendamento excluído.");
      }
      setConfirming(null);
      setDetails(null);
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível concluir a ação."));
    } finally {
      setBusy(false);
    }
  }

  async function aceitarProposta(item: AgendamentoResponseDto) {
    setBusy(true);
    try {
      await agendamentoService.aceitarProposta(item.id);
      notice("Novo horário confirmado.");
      setDetails(null);
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível aceitar o novo horário."));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title="Meus"
        accent="agendamentos"
        description="Acompanhe, remarque ou cancele os atendimentos do seu pet."
        action={<Link className="zoop-primary-button" href="/servicos"><Plus /> Agendar novo serviço</Link>}
      />

      <div className="zoop-appointments-layout">
        <section className="zoop-reveal">
          <div className="zoop-tabs" role="tablist" aria-label="Filtrar agendamentos">
            {(["Próximos", "Concluídos", "Cancelados"] as Tab[]).map((label) => <button type="button" role="tab" aria-selected={tab === label} className={tab === label ? "is-active" : ""} onClick={() => setTab(label)} key={label}>{label}</button>)}
          </div>
          {dayFilter && (
            <div className="zoop-filter-chip">
              Dia {dayFilter.toLocaleDateString("pt-BR", { day: "2-digit", month: "long" })}
              <button type="button" onClick={() => setDayFilter(null)} aria-label="Remover filtro de dia"><X /></button>
            </div>
          )}
          <div className="zoop-appointment-list">
            {error ? (
              <div className="zoop-panel"><ErrorState message="Não foi possível carregar seus agendamentos." onRetry={load} /></div>
            ) : appointments === null ? (
              <div className="zoop-panel"><LoadingState label="Carregando agendamentos..." /></div>
            ) : visible.length ? visible.map((appointment) => {
              const date = parseBackendDate(appointment.dataHora);
              const proposta = propostaDe(appointment);
              return (
                <article className={`zoop-panel zoop-appointment-card zoop-appointment-card--${tomDoAgendamento(appointment)}`} key={appointment.id}>
                  <time><span>{date.toLocaleDateString("pt-BR", { month: "short" }).toUpperCase().replace(".", "")}</span><strong>{pad(date.getDate())}</strong><small>{date.toLocaleDateString("pt-BR", { weekday: "short" }).toUpperCase().replace(".", "")}</small></time>
                  <PetAvatar size="md" name={appointment.pet?.nome} photoUrl={appointment.pet?.fotoUrl} />
                  <div className="zoop-appointment-card__copy">
                    <h2>{servicoEDuracao(appointment)} · {appointment.pet?.nome}</h2>
                    <p><Stethoscope /> {appointment.prestador?.nomePrestador}</p>
                    <span>{formatPrestadorType(appointment.prestador?.type)}</span>
                    <small><CalendarDays /> {formatDateTime(appointment.dataHora)}</small>
                    <small>{appointment.atendimentoDomiciliar ? <><Home /> {appointment.enderecoAtendimento || "Atendimento domiciliar"}</> : <><MapPin /> {placeOf(appointment.prestador)}</>}</small>
                  </div>
                  <div className="zoop-appointment-card__actions">
                    <StatusPill tone={tomDoAgendamento(appointment)}>{temPropostaAberta(appointment) ? "Novo horário proposto" : statusLabel(appointment.status)}</StatusPill>
                    <button className="zoop-primary-button" type="button" onClick={() => setDetails(appointment)}>Ver detalhes</button>
                    {podeMudar(appointment) && (
                      <button className="zoop-secondary-button" type="button" onClick={() => setConfirming({ type: "cancelar", item: appointment })}>Cancelar</button>
                    )}
                  </div>
                  {proposta && (
                    <div className="zoop-proposta">
                      <CalendarClock />
                      <p>
                        <strong>{appointment.prestador?.nomePrestador} propôs um novo horário: {formatDateTime(proposta)}</strong>
                        {appointment.motivoProposta && <span>Motivo: “{appointment.motivoProposta}”</span>}
                      </p>
                      <div className="zoop-proposta__acoes">
                        <button className="zoop-primary-button" type="button" onClick={() => aceitarProposta(appointment)} disabled={busy}><Check /> Aceitar novo horário</button>
                        <button className="zoop-secondary-button" type="button" onClick={() => setEditing(appointment)}>Escolher outro horário</button>
                      </div>
                    </div>
                  )}
                </article>
              );
            }) : (
              <div className="zoop-panel">
                <EmptyState
                  title={dayFilter ? "Nada neste dia" : `Nenhum agendamento ${tab === "Próximos" ? "próximo" : tab === "Concluídos" ? "concluído" : "cancelado"}`}
                  description={tab === "Próximos" ? "Encontre um profissional e agende um atendimento." : "Quando houver registros, eles aparecerão aqui."}
                  action={tab === "Próximos" && !dayFilter ? <Link className="zoop-primary-button" href="/servicos">Encontrar profissionais</Link> : undefined}
                />
              </div>
            )}
          </div>
        </section>

        <aside className="zoop-panel zoop-calendar zoop-reveal">
          <div className="zoop-calendar__heading">
            <button type="button" aria-label="Mês anterior" onClick={() => shiftMonth(-1)}><ChevronLeft /></button>
            <h2>{capitalize(month.toLocaleDateString("pt-BR", { month: "long", year: "numeric" }))}</h2>
            <button type="button" aria-label="Próximo mês" onClick={() => shiftMonth(1)}><ChevronRight /></button>
          </div>
          <div className="zoop-calendar__week">{WEEKDAYS.map((label) => <span key={label}>{label}</span>)}</div>
          <div className="zoop-calendar__days">
            {calendar.map((date, index) => {
              if (!date) return <span key={`empty-${index}`} />;
              const sinal = SINAIS.find((item) => item.id === sinaisDoMes.get(date.getDate()));
              return (
                <button
                  type="button"
                  className={[
                    monthAppointments.some((item) => sameDay(parseBackendDate(item.dataHora), date)) ? "has-event" : "",
                    sinal ? `sinal-${sinal.id}` : "",
                    dayFilter && sameDay(dayFilter, date) ? "is-selected" : "",
                  ].join(" ").trim()}
                  onClick={() => selectDay(date)}
                  aria-label={sinal ? `${date.getDate()}: ${sinal.rotulo}` : undefined}
                  title={sinal?.rotulo}
                  key={date.toISOString()}
                >
                  {date.getDate()}
                </button>
              );
            })}
          </div>
          <div className="zoop-calendar__legend">
            <span><i /> {monthAppointments.length} {monthAppointments.length === 1 ? "agendamento" : "agendamentos"} no mês</span>
            {ORDEM_DA_LEGENDA.filter((id) => [...sinaisDoMes.values()].includes(id)).map((id) => (
              <span className={`sinal-${id}`} key={id}><i /> {SINAIS.find((sinal) => sinal.id === id)?.rotulo}</span>
            ))}
          </div>
          <div className="zoop-calendar__next">
            <CalendarDays />
            <div>
              <strong>{nextOpen ? `${nextOpen.servico || "Atendimento"} · ${nextOpen.pet?.nome}` : "Nenhum atendimento futuro"}</strong>
              <span>{nextOpen ? formatDateTime(nextOpen.dataHora) : "Agende pelo perfil de um profissional."}</span>
            </div>
          </div>
        </aside>
      </div>

      {details && (
        <Modal onClose={() => setDetails(null)} labelledBy="appointment-details-title">
          <span className="zoop-eyebrow">Agendamento #{details.id}</span>
          <h2 id="appointment-details-title">{details.servico || "Atendimento"}</h2>
          <StatusPill tone={tomDoAgendamento(details)}>{temPropostaAberta(details) ? "Novo horário proposto" : statusLabel(details.status)}</StatusPill>
          <dl className="zoop-detail-grid zoop-detail-grid--spaced">
            <div><dt>Data e horário</dt><dd>{formatDateTime(details.dataHora)}</dd></div>
            {propostaDe(details) && <div><dt>Novo horário proposto</dt><dd>{formatDateTime(propostaDe(details) ?? "")}{details.motivoProposta && ` — “${details.motivoProposta}”`}</dd></div>}
            <div><dt>Pet</dt><dd>{details.pet?.nome} ({details.pet?.especie})</dd></div>
            <div><dt>Profissional</dt><dd><Link href={`/profissionais/${details.prestador.id}`}>{details.prestador.nomePrestador}</Link></dd></div>
            <div><dt>Tipo</dt><dd>{formatPrestadorType(details.prestador.type)}</dd></div>
            <div className="is-wide"><dt>Local</dt><dd>{details.atendimentoDomiciliar ? `Domiciliar — ${details.enderecoAtendimento ?? ""}` : placeOf(details.prestador)}</dd></div>
            {details.prestador.telefone && <div><dt>Telefone</dt><dd>{details.prestador.telefone}</dd></div>}
            {details.prestador.antecedenciaCancelamentoHoras ? <div className="is-wide"><dt>Cancelamento</dt><dd>Pelo app {prazoDeCancelamento(details.prestador.antecedenciaCancelamentoHoras)} do horário confirmado.{foraDoPrazo(details) && " O prazo já passou: para cancelar ou remarcar, fale com o profissional pelo chat."}</dd></div> : null}
            <div><dt>E-mail</dt><dd>{details.prestador.email}</dd></div>
          </dl>
          <div className="zoop-modal-actions">
            {propostaDe(details) && <button className="zoop-primary-button" type="button" onClick={() => aceitarProposta(details)} disabled={busy}><Check /> Aceitar novo horário</button>}
            {podeMudar(details) && <button className="zoop-secondary-button" type="button" onClick={() => { setEditing(details); setDetails(null); }}><Pencil /> {propostaDe(details) ? "Escolher outro horário" : "Remarcar"}</button>}
            {podeMudar(details) && <button className="zoop-secondary-button" type="button" onClick={() => setConfirming({ type: "cancelar", item: details })}>Cancelar</button>}
            {isOpen(details) && (
              <button className="zoop-secondary-button" type="button" onClick={() => baixarNaAgenda({
                id: details.id,
                titulo: `${details.servico || "Atendimento"} de ${details.pet.nome} — ${details.prestador.nomePrestador}`,
                inicio: parseBackendDate(details.dataHora),
                minutos: details.duracaoMinutos || 30,
                local: details.atendimentoDomiciliar ? details.enderecoAtendimento ?? undefined : placeOf(details.prestador),
                descricao: "Agendado pela Zoop.",
              })}><CalendarPlus /> Adicionar à agenda</button>
            )}
            {details.status === "CANCELADO" && <button className="zoop-danger-button" type="button" onClick={() => setConfirming({ type: "excluir", item: details })}><Trash2 /> Excluir</button>}
          </div>
        </Modal>
      )}

      {editing && (
        <RescheduleModal
          appointment={editing}
          pets={pets}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            notice(propostaDe(editing) ? "Horário enviado. O profissional vai precisar aceitar." : "Agendamento atualizado.");
            load();
          }}
        />
      )}

      {confirming && (
        <Modal onClose={() => !busy && setConfirming(null)} labelledBy="confirm-title">
          <span className="zoop-eyebrow">{confirming.type === "cancelar" ? "Cancelar agendamento" : "Excluir agendamento"}</span>
          <h2 id="confirm-title">{confirming.type === "cancelar" ? "Cancelar este atendimento?" : "Excluir este registro?"}</h2>
          <p className="zoop-modal__lead">
            {confirming.item.servico || "Atendimento"} com {confirming.item.prestador.nomePrestador} em {formatDateTime(confirming.item.dataHora)}.
            {confirming.type === "excluir" && " O registro será apagado permanentemente."}
          </p>
          {confirming.type === "cancelar" && confirming.item.serie && (
            <label className="zoop-auth-termos">
              <input type="checkbox" checked={!!confirming.serie} onChange={(event) => setConfirming({ ...confirming, serie: event.target.checked })} />
              <span>Cancelar também os próximos desta série semanal</span>
            </label>
          )}
          <div className="zoop-modal-actions">
            <button className="zoop-secondary-button" type="button" onClick={() => setConfirming(null)} disabled={busy}>Voltar</button>
            <button className="zoop-danger-button" type="button" onClick={runConfirmed} disabled={busy}>{busy ? "Aguarde..." : confirming.type === "cancelar" ? "Cancelar atendimento" : "Excluir"}</button>
          </div>
        </Modal>
      )}
    </div>
  );
}

function RescheduleModal({
  appointment,
  pets,
  onClose,
  onSaved,
}: {
  appointment: AgendamentoResponseDto;
  pets: PetResponseDto[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const current = parseBackendDate(appointment.dataHora);
  const dataOriginal = `${current.getFullYear()}-${pad(current.getMonth() + 1)}-${pad(current.getDate())}`;
  const horaOriginal = `${pad(current.getHours())}:${pad(current.getMinutes())}`;
  const [date, setDate] = useState(dataOriginal);
  const [time, setTime] = useState(horaOriginal);
  // A semana e as datas bloqueadas só vêm no perfil individual do profissional.
  const [agenda, setAgenda] = useState<PrestadorResumo & Partial<PrestadorResponseDto>>(appointment.prestador);
  const [ocupados, setOcupados] = useState<{ dia: string; lista: string[] }>({ dia: "", lista: [] });
  const [confirmados, setConfirmados] = useState<{ dia: string; lista: string[] }>({ dia: "", lista: [] });
  const [petId, setPetId] = useState(appointment.pet?.id ?? pets[0]?.id);
  const [domiciliar, setDomiciliar] = useState(!!appointment.atendimentoDomiciliar);
  const [endereco, setEndereco] = useState(appointment.enderecoAtendimento ?? "");
  const [ponto, setPonto] = useState<Ponto | null>(
    appointment.latitudeAtendimento != null && appointment.longitudeAtendimento != null
      ? { lat: appointment.latitudeAtendimento, lng: appointment.longitudeAtendimento }
      : null,
  );
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [minDate] = useState(() => {
    const today = new Date();
    return `${today.getFullYear()}-${pad(today.getMonth() + 1)}-${pad(today.getDate())}`;
  });

  useEffect(() => {
    let cancelado = false;
    prestadorService.buscarPorId(appointment.prestador.id).then((dados) => { if (!cancelado) setAgenda(dados); }).catch(() => undefined);
    return () => {
      cancelado = true;
    };
  }, [appointment.prestador.id]);

  // Horários já ocupados do profissional no dia escolhido (os confirmados nem aparecem na lista). Com o serviço do
  // atendimento: a clínica que atende serviços diferentes juntos só conta os do mesmo serviço.
  useEffect(() => {
    if (!date) return;
    let cancelado = false;
    prestadorService.horariosOcupados(appointment.prestador.id, date, appointment.servico)
      .then((lista) => { if (!cancelado) setOcupados({ dia: date, lista }); })
      .catch(() => { if (!cancelado) setOcupados({ dia: date, lista: [] }); });
    prestadorService.horariosConfirmados(appointment.prestador.id, date, appointment.servico)
      .then((lista) => { if (!cancelado) setConfirmados({ dia: date, lista }); })
      .catch(() => { if (!cancelado) setConfirmados({ dia: date, lista: [] }); });
    return () => {
      cancelado = true;
    };
  }, [appointment.prestador.id, appointment.servico, date]);

  // Mesmos horários oferecidos no agendamento: dentro do atendimento do profissional (ou do horário próprio do
  // serviço) e ainda livres.
  const [ano, mes, dia] = date.split("-").map(Number);
  const duracao = appointment.duracaoMinutos ?? SLOT_MINUTES;
  const slots = date ? slotsFor(new Date(ano, mes - 1, dia), agendaDoServico(agenda, appointment.servico), undefined, duracao) : [];
  // O horário atual deste agendamento não conta como ocupado: manter o mesmo horário é permitido.
  // O horário atual deste agendamento e o que o profissional propôs para ele são reservas dele mesmo:
  // não contam como ocupados, então o tutor pode manter o atual ou escolher o proposto.
  const proposta = appointment.dataHoraProposta ? parseBackendDate(appointment.dataHoraProposta) : null;
  const dataProposta = proposta ? `${proposta.getFullYear()}-${pad(proposta.getMonth() + 1)}-${pad(proposta.getDate())}` : "";
  const horaProposta = proposta ? `${pad(proposta.getHours())}:${pad(proposta.getMinutes())}` : "";
  const deste = (hora: string) => (date === dataOriginal && cobre(horaOriginal, duracao, hora)) || (date === dataProposta && cobre(horaProposta, duracao, hora));
  const outros = (ocupados.dia === date ? ocupados.lista : []).filter((hora) => !deste(hora));
  // Confirmados de outros atendimentos somem da lista; os outros ocupados aparecem como "(ocupado)".
  const horarios = slots.filter((hora) => !isTaken(hora, (confirmados.dia === date ? confirmados.lista : []).filter((c) => !deste(c)), duracao));
  const horaValida = horarios.includes(time) && !isTaken(time, outros, duracao);

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    if (!horaValida) {
      setError(slots.length ? "Escolha um dos horários disponíveis." : "O profissional não atende nesse dia. Escolha outra data.");
      return;
    }
    const [hours, minutes] = time.split(":").map(Number);
    const next = new Date(ano, mes - 1, dia, hours, minutes);
    if (domiciliar && !ponto) {
      setError("Escolha o endereço nas sugestões ou marque o local no mapa.");
      return;
    }
    if (domiciliar && !endereco.trim()) {
      setError("Informe o endereço para o atendimento domiciliar.");
      return;
    }
    setSaving(true);
    try {
      await agendamentoService.atualizar(appointment.id, {
        dataHora: toBackendDateTime(next),
        petId,
        atendimentoDomiciliar: domiciliar,
        enderecoAtendimento: domiciliar ? endereco.trim() : "",
        latitudeAtendimento: domiciliar ? ponto?.lat : undefined,
        longitudeAtendimento: domiciliar ? ponto?.lng : undefined,
      });
      onSaved();
    } catch (err) {
      setError(errorMessage(err, "Não foi possível remarcar o agendamento."));
      setSaving(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="reschedule-title">
      <span className="zoop-eyebrow">{propostaDe(appointment) ? "Escolher outro horário" : "Remarcar"}</span>
      <h2 id="reschedule-title">{appointment.servico || "Atendimento"} com {appointment.prestador.nomePrestador}</h2>
      {propostaDe(appointment) && <p className="zoop-modal__lead">O profissional vai precisar aceitar o horário que você escolher.</p>}
      <form className="zoop-form-grid" onSubmit={submit}>
        <label><span>Data</span><input type="date" min={minDate} value={date} onChange={(event) => setDate(event.target.value)} required /></label>
        <label>
          <span>Horário</span>
          <select value={horaValida ? time : ""} onChange={(event) => setTime(event.target.value)} disabled={horarios.length === 0} required>
            <option value="" disabled>{horarios.length ? "Escolha um horário" : slots.length ? "Sem horários livres nesse dia" : "Sem horários nesse dia"}</option>
            {horarios.map((hora) => {
              const ocupado = isTaken(hora, outros, duracao);
              return <option key={hora} value={hora} disabled={ocupado}>{hora}{ocupado ? " (ocupado)" : ""}</option>;
            })}
          </select>
        </label>
        {date && slots.length === 0 && <p className="zoop-booking-hint is-wide">O profissional não atende nesse dia. Escolha outra data.</p>}
        {pets.length > 0 && (
          <label className="is-wide"><span>Pet</span><select value={petId} onChange={(event) => setPetId(Number(event.target.value))}>{pets.map((pet) => <option key={pet.id} value={pet.id}>{pet.nome}</option>)}</select></label>
        )}
        <label className="zoop-check-row is-wide"><input type="checkbox" checked={domiciliar} onChange={(event) => setDomiciliar(event.target.checked)} /> Atendimento domiciliar</label>
        {domiciliar && <div className="zoop-booking-map is-wide"><MapaLocal value={ponto} onChange={(novo) => { setPonto(novo); setError(""); }} endereco={endereco} onEndereco={setEndereco} center={appointment.prestador.latitude != null && appointment.prestador.longitude != null ? { lat: appointment.prestador.latitude, lng: appointment.prestador.longitude } : null} /></div>}
        {error && <p className="zoop-auth-error is-wide" role="alert">{error}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={saving}>{saving ? "Salvando..." : "Salvar alterações"}</button>
        </div>
      </form>
    </Modal>
  );
}
