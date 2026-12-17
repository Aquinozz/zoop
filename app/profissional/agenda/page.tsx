"use client";

import { useCallback, useEffect, useMemo, useRef, useState, useSyncExternalStore, type CSSProperties } from "react";
import { useRouter } from "next/navigation";
import { CalendarClock, CalendarDays, CalendarPlus, Check, CheckCheck, ChevronLeft, ChevronRight, Home, MapPin, MessageCircle, Stethoscope, UserX, X } from "lucide-react";

import { FichaDoPet } from "@/components/zoop/ficha-pet";
import { useZoopNotice } from "@/components/zoop/app-shell";
import { MapaLocal } from "@/components/zoop/map";
import { EmptyState, ErrorState, LoadingState, Modal, PageIntro, PersonAvatar, PetAvatar, StatusPill } from "@/components/zoop/ui";
import { agendaDoServico, cobre, isTaken, isoDay, SLOT_MINUTES, slotsFor } from "@/lib/agenda";
import { agendamentoService, chatService, prestadorService } from "@/lib/services";
import { anos, capitalize, errorMessage, formatDateTime, formatTime, initialsOf, parseBackendDate, sameDay, servicoEDuracao, statusLabel, statusTone, temPropostaAberta, toBackendDateTime, tomDoAgendamento } from "@/lib/format";
import type { AgendamentoResponseDto, AppointmentStatus, PrestadorResponseDto, PrestadorResumo } from "@/lib/types";
import { baixarNaAgenda } from "@/lib/ics";

const FIRST_HOUR = 7;
const LAST_HOUR = 20;
const hours = Array.from({ length: LAST_HOUR - FIRST_HOUR + 1 }, (_, index) => `${String(FIRST_HOUR + index).padStart(2, "0")}:00`);
const dayNames = ["Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"];

/** "Hoje" abre o dia de hoje e "Mês" o mês inteiro; tocar de novo na opção ativa volta para a semana. */
type Visao = "dia" | "semana" | "mes";
const VISOES: { id: Visao; label: string }[] = [
  { id: "dia", label: "Hoje" },
  { id: "semana", label: "Semana" },
  { id: "mes", label: "Mês" },
];
const TEXTOS: Record<Visao, { anterior: string; proximo: string; vazio: string; livre: string }> = {
  dia: { anterior: "Dia anterior", proximo: "Próximo dia", vazio: "Nenhum atendimento neste dia.", livre: "Dia livre" },
  semana: { anterior: "Semana anterior", proximo: "Próxima semana", vazio: "Nenhum atendimento nesta semana.", livre: "Semana livre" },
  mes: { anterior: "Mês anterior", proximo: "Próximo mês", vazio: "Nenhum atendimento neste mês.", livre: "Mês livre" },
};
/** Ordem da legenda de cores: concluído, confirmado, aguardando (e depois remarcado e cancelado). */
const LEGENDA: AppointmentStatus[] = ["FINALIZADO", "CONFIRMADO", "AGENDADO"];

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
    { status: "NAO_COMPARECEU", label: "Não compareceu", message: "Falta registrada." },
    { status: "CANCELADO", label: "Cancelar", message: "Atendimento cancelado." },
  ],
  FINALIZADO: [],
  CANCELADO: [],
  NAO_COMPARECEU: [],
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

function addDays(date: Date, days: number) {
  const next = new Date(date);
  next.setDate(date.getDate() + days);
  return next;
}

function startOfDay(date: Date) {
  const day = new Date(date);
  day.setHours(0, 0, 0, 0);
  return day;
}

export default function ProfessionalAgenda() {
  const notice = useZoopNotice();
  const router = useRouter();
  // Atendimentos junto com o período a que pertencem: enquanto não forem do período na tela, ela mostra "Carregando".
  const [appointments, setAppointments] = useState<{ de: string; ate: string; lista: AgendamentoResponseDto[] } | null>(null);
  const [error, setError] = useState(false);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [today] = useState(() => new Date());
  const [visao, setVisao] = useState<Visao>("semana");
  // Dia de referência: o dia aberto em "Hoje", qualquer dia da semana exibida ou do mês exibido.
  const [referencia, setReferencia] = useState(() => startOfDay(new Date()));
  const weekStart = useMemo(() => mondayOf(referencia), [referencia]);
  const detalhesRef = useRef<HTMLElement>(null);
  const [showCancelled, setShowCancelled] = useState(false);
  const [mostrarVazios, setMostrarVazios] = useState(false);
  const [mobileDay, setMobileDay] = useState(() => (new Date().getDay() + 6) % 7);
  const [pending, setPending] = useState<{ item: AgendamentoResponseDto; status: AppointmentStatus; label: string; message: string; serie?: boolean } | null>(null);
  const [proposing, setProposing] = useState<AgendamentoResponseDto | null>(null);
  const [busy, setBusy] = useState(false);
  // Relógio da tela (atualiza a cada 30 s): o "Finalizar" só libera quando chega o horário do atendimento, igual ao backend.
  const [agora, setAgora] = useState(() => Date.now());
  useEffect(() => {
    const timer = window.setInterval(() => setAgora(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);
  const antesDoHorario = (item: AgendamentoResponseDto) => parseBackendDate(item.dataHora).getTime() > agora;
  // Finalizar só aparece no dia do atendimento, a partir do horário dele; fora disso ficam Cancelar e Propor outro horário.
  const podeFinalizar = (item: AgendamentoResponseDto) => sameDay(parseBackendDate(item.dataHora), new Date(agora)) && !antesDoHorario(item);

  // Período exibido: o dia, a semana (segunda a domingo) ou as semanas inteiras que cobrem o mês.
  const periodo = useMemo(() => {
    if (visao === "dia") return { de: referencia, ate: referencia };
    if (visao === "mes") {
      const primeiro = new Date(referencia.getFullYear(), referencia.getMonth(), 1);
      const ultimo = new Date(referencia.getFullYear(), referencia.getMonth() + 1, 0);
      return { de: mondayOf(primeiro), ate: addDays(mondayOf(ultimo), 6) };
    }
    return { de: weekStart, ate: addDays(weekStart, 6) };
  }, [referencia, visao, weekStart]);
  const de = isoDay(periodo.de);
  const ate = isoDay(periodo.ate);

  // Só o período exibido é pedido ao servidor. Trocando de período rápido, vale só a resposta do último pedido.
  const ultimoPedido = useRef(0);
  const load = useCallback(() => {
    const pedido = ++ultimoPedido.current;
    agendamentoService
      .listar({ de, ate })
      .then((data) => { if (pedido === ultimoPedido.current) { setAppointments({ de, ate, lista: data }); setError(false); } })
      .catch(() => { if (pedido === ultimoPedido.current) setError(true); });
  }, [de, ate]);
  // Tocar na visão que já está aberta (ex.: "Semana" na semana atual) não muda o período: os dados continuam valendo.
  const carregando = !appointments || appointments.de !== de || appointments.ate !== ate;

  useEffect(load, [load]);

  const weekDays = useMemo(() => dayNames.map((name, index) => ({ name, date: addDays(weekStart, index) })), [weekStart]);

  const weekEnd = weekDays[6].date;
  // Colunas da grade: os 7 dias da semana ou só o dia aberto em "Hoje".
  const colunas = useMemo(
    () => (visao === "dia" ? [{ name: dayNames[(referencia.getDay() + 6) % 7], date: referencia }] : weekDays),
    [referencia, visao, weekDays],
  );

  const doPeriodo = useMemo(() => {
    const end = new Date(periodo.ate);
    end.setHours(23, 59, 59, 999);
    return (appointments?.lista ?? [])
      .filter((item) => {
        const date = parseBackendDate(item.dataHora);
        return date >= periodo.de && date <= end && (showCancelled || item.status !== "CANCELADO");
      })
      .sort((a, b) => parseBackendDate(a.dataHora).getTime() - parseBackendDate(b.dataHora).getTime() || a.id - b.id);
  }, [appointments, periodo, showCancelled]);

  const events = useMemo(() => doPeriodo.map((item) => {
    const date = parseBackendDate(item.dataHora);
    const column = visao === "dia" ? 0 : (date.getDay() + 6) % 7;
    const row = Math.max(0, Math.min(hours.length - 1, date.getHours() - FIRST_HOUR));
    return { item, column, row };
  }), [doPeriodo, visao]);

  const slots = useMemo(() => {
    const groups = new Map<string, typeof events>();
    for (const event of events) {
      const key = `${event.column}-${event.row}`;
      groups.set(key, [...(groups.get(key) ?? []), event]);
    }
    return [...groups.values()];
  }, [events]);

  // Agenda compacta: a grade mostra só as horas com atendimento (no celular, as do dia aberto; no tablet e no
  // computador, as da semana). "Mostrar horários vazios" volta para o dia inteiro (7h às 20h).
  const celular = useCelular();
  const eventosVisiveis = useMemo(
    () => (celular && visao === "semana" ? events.filter((event) => event.column === mobileDay) : events),
    [celular, events, mobileDay, visao],
  );
  const compacta = !mostrarVazios && eventosVisiveis.length > 0;
  // Sem atendimento no que está na tela, a grade vazia dá lugar a um aviso (a não ser com "Mostrar horários vazios").
  const semGrade = !mostrarVazios && !eventosVisiveis.length;
  // No celular a semana mostra um dia por vez: o aviso diz qual dia está aberto (o cabeçalho some quando ele está vazio).
  const diaDoCelular = weekDays[mobileDay];
  const avisoVazio = celular && visao === "semana"
    ? `Nenhum atendimento ${mobileDay >= 5 ? "no" : "na"} ${diaDoCelular.name.toLowerCase()}, ${diaDoCelular.date.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })}.`
    : TEXTOS[visao].vazio;
  const linhas = useMemo(
    () => (compacta ? [...new Set(eventosVisiveis.map((event) => event.row))].sort((a, b) => a - b) : hours.map((_, linha) => linha)),
    [compacta, eventosVisiveis],
  );
  const atendimentosPorDia = useMemo(
    () => colunas.map((_, indice) => events.filter((event) => event.column === indice).length),
    [colunas, events],
  );

  // Sem nada escolhido, os detalhes mostram o primeiro atendimento do que está na tela. No celular, só do dia aberto:
  // dia vazio fica "Dia livre" (mostrar o de outro dia parecia que a tela não tinha mudado).
  const selected = useMemo(() => {
    const escolhido = doPeriodo.find((item) => item.id === selectedId);
    if (escolhido) return escolhido;
    if (celular && visao === "semana") return eventosVisiveis[0]?.item ?? null;
    return eventosVisiveis[0]?.item ?? doPeriodo[0] ?? null;
  }, [celular, doPeriodo, eventosVisiveis, selectedId, visao]);

  /** `diaDoCelular`: dia aberto na semana do celular (padrão: o próprio dia de referência). */
  function irPara(novaVisao: Visao, dia: Date, diaDoCelular = (dia.getDay() + 6) % 7) {
    setVisao(novaVisao);
    setReferencia(startOfDay(dia));
    if (novaVisao === "semana") setMobileDay(diaDoCelular);
    setSelectedId(null);
  }

  // Ao sair do mês, volta para a semana de hoje se ele estiver no mês exibido; senão, para a primeira semana dele.
  const diaDoMes = () => (referencia.getMonth() === today.getMonth() && referencia.getFullYear() === today.getFullYear() ? today : referencia);

  function escolherVisao(nova: Visao) {
    if (nova === "semana") irPara("semana", visao === "semana" ? today : visao === "mes" ? diaDoMes() : referencia);
    else if (nova === visao) irPara("semana", visao === "mes" ? diaDoMes() : referencia);
    else irPara(nova, nova === "dia" ? today : referencia);
  }

  function mover(delta: number) {
    if (visao === "mes") irPara("mes", new Date(referencia.getFullYear(), referencia.getMonth() + delta, 1));
    else if (visao === "dia") irPara("dia", addDays(referencia, delta));
    // Trocando de semana no celular, continua no mesmo dia da semana que estava aberto.
    else irPara("semana", addDays(referencia, delta * 7), mobileDay);
  }

  function selecionar(id: number) {
    setSelectedId(id);
    // Quando os detalhes ficam embaixo da agenda (tablet e celular), rola até eles se começarem na metade de baixo da
    // tela (aparecia só o título, sem as informações e os botões).
    const detalhes = detalhesRef.current;
    if (detalhes && detalhes.getBoundingClientRect().top > window.innerHeight / 2) {
      const semMovimento = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      detalhes.scrollIntoView({ behavior: semMovimento ? "auto" : "smooth", block: "start" });
    }
  }

  const diaPorExtenso = referencia.toLocaleDateString("pt-BR", { weekday: "long", day: "2-digit", month: "2-digit", year: "numeric" });
  const rotulo = visao === "dia"
    ? (sameDay(referencia, today) ? `Hoje, ${diaPorExtenso}` : capitalize(diaPorExtenso))
    : visao === "mes"
      ? capitalize(referencia.toLocaleDateString("pt-BR", { month: "long", year: "numeric" }))
      : `${weekStart.toLocaleDateString("pt-BR")} — ${weekEnd.toLocaleDateString("pt-BR")}`;

  async function applyStatus() {
    if (!pending) return;
    setBusy(true);
    try {
      await agendamentoService.atualizarStatus(pending.item.id, pending.status, pending.serie);
      notice(pending.message);
      setPending(null);
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível atualizar o atendimento."));
    } finally {
      setBusy(false);
    }
  }

  async function conversarCom(tutorId: number) {
    try {
      const conversa = await chatService.iniciar(tutorId);
      router.push(`/mensagens?c=${conversa.id}`);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível abrir a conversa."));
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title="Minha agenda"
        description="Veja o dia, a semana ou o mês, confirme solicitações e finalize atendimentos."
      />
      <div className="zoop-agenda-toolbar zoop-reveal">
        <div
          className="zoop-resumo-periodo__opcoes zoop-agenda-visoes"
          role="group"
          aria-label="Ver a agenda por"
          style={{ "--indice": VISOES.findIndex((item) => item.id === visao), "--opcoes": VISOES.length } as CSSProperties}
        >
          {VISOES.map((item) => (
            <button type="button" aria-pressed={visao === item.id} className={visao === item.id ? "is-active" : ""} onClick={() => escolherVisao(item.id)} key={item.id}>
              {item.label}
            </button>
          ))}
        </div>
        <button type="button" aria-label={TEXTOS[visao].anterior} onClick={() => mover(-1)}><ChevronLeft /></button>
        <strong>{rotulo}</strong>
        <button type="button" aria-label={TEXTOS[visao].proximo} onClick={() => mover(1)}><ChevronRight /></button>
        <label className="zoop-agenda-toggle"><input type="checkbox" checked={showCancelled} onChange={(event) => setShowCancelled(event.target.checked)} /> Mostrar cancelados</label>
        {visao !== "mes" && <label className="zoop-agenda-toggle"><input type="checkbox" checked={mostrarVazios} onChange={(event) => setMostrarVazios(event.target.checked)} /> Mostrar horários vazios</label>}
      </div>

      {visao === "semana" && <div className="zoop-agenda-days zoop-reveal" role="tablist" aria-label="Dia da semana">
        {weekDays.map(({ name, date }, index) => (
          <button
            type="button"
            role="tab"
            aria-selected={mobileDay === index}
            className={`${mobileDay === index ? "is-active" : ""} ${sameDay(date, today) ? "is-today" : ""}`.trim()}
            onClick={() => { setMobileDay(index); setSelectedId(null); }}
            key={name}
          >
            <span>{name.slice(0, 3)}</span>
            <strong>{date.getDate()}</strong>
            {events.some((event) => event.column === index) && <i aria-label="Tem atendimentos" />}
          </button>
        ))}
      </div>}

      <div className="zoop-agenda-layout">
        <section className={`zoop-panel zoop-week-calendar zoop-week-calendar--${visao} zoop-reveal`} data-day={visao === "dia" ? 0 : mobileDay}>
          {error ? (
            <ErrorState message="Não foi possível carregar a agenda." onRetry={load} />
          ) : carregando ? (
            <LoadingState label="Carregando agenda..." />
          ) : visao === "mes" ? (
            <AgendaDoMes
              inicio={periodo.de}
              fim={periodo.ate}
              mes={referencia.getMonth()}
              hoje={today}
              atendimentos={doPeriodo}
              selecionado={selected?.id ?? null}
              onDia={(dia) => irPara("dia", dia)}
              onAtendimento={selecionar}
            />
          ) : (
            <div className="zoop-week-calendar__scroll">
              {/* Cabeçalho com os dias só na semana (em "Hoje" a data já está na barra de cima). No celular, com o dia
                  aberto vazio, ele também sai e fica só o aviso. */}
              {visao === "semana" && !(celular && semGrade) && <div className="zoop-week-calendar__header">
                <span />
                {colunas.map(({ name, date }, index) => (
                  <div className={`${sameDay(date, today) ? "is-today" : ""} ${atendimentosPorDia[index] ? "tem-atendimento" : "sem-atendimento"}`.trim()} data-col={index} key={name}>
                    <strong>{name}</strong>
                    <small>{date.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })}</small>
                    {atendimentosPorDia[index] > 0 && (
                      <span className="zoop-week-calendar__contagem" aria-label={`${atendimentosPorDia[index]} ${atendimentosPorDia[index] === 1 ? "atendimento" : "atendimentos"}`}>{atendimentosPorDia[index]}</span>
                    )}
                  </div>
                ))}
              </div>}
              {semGrade ? <div className="zoop-agenda-empty">{avisoVazio}</div> : <div className="zoop-week-calendar__body" style={{ "--linhas": linhas.length } as CSSProperties}>
                <div className="zoop-week-calendar__times">{linhas.map((linha) => <span key={linha}>{hours[linha]}</span>)}</div>
                <div className="zoop-week-calendar__grid">
                  {linhas.flatMap((linha) => colunas.map(({ name }, index) => <span data-col={index} key={`${name}-${linha}`} />))}
                </div>
                {slots.map((group) => (
                  <div
                    className="zoop-agenda-slot"
                    data-col={group[0].column}
                    data-count={group.length}
                    style={{ gridColumn: group[0].column + 2, gridRow: `${linhas.indexOf(group[0].row) + 1} / span 1` }}
                    key={`${group[0].column}-${group[0].row}`}
                  >
                    {group.map(({ item, row }) => {
                      // A linha da grade já diz a hora: a caixa só repete o horário quando ele é outro (10:30 na linha
                      // das 10:00, por exemplo). Para leitor de tela a hora vai junto com o status.
                      const hora = formatTime(item.dataHora);
                      const horaNaCaixa = hora !== hours[row];
                      return (
                      <button
                        type="button"
                        className={`zoop-agenda-event zoop-agenda-event--${tomDoAgendamento(item)} ${item.status === "CANCELADO" ? "is-cancelled" : ""} ${selected?.id === item.id ? "is-selected" : ""} ${emAberto(item) && item.dataHoraProposta ? "has-proposta" : ""}`}
                        onClick={() => selecionar(item.id)}
                        data-status={item.status}
                        key={item.id}
                        title={`${hora} · ${servicoEDuracao(item)} · ${item.pet.nome} (tutor(a): ${item.tutor.nome}) · ${emAberto(item) && item.dataHoraProposta ? "novo horário proposto" : statusLabel(item.status)}`}
                      >
                        {horaNaCaixa && <span>{hora}</span>}<strong>{servicoEDuracao(item)}</strong><small>{item.pet.nome} · {item.tutor.nome}</small>
                        {emAberto(item) && item.dataHoraProposta && <CalendarClock className="zoop-agenda-event__remarcado" aria-hidden="true" />}
                        {/* O status vem pela cor da caixa; o texto fica só para leitor de tela (e no title, ao passar o mouse). */}
                        <span className="sr-only">{horaNaCaixa ? "" : `${hora} · `}{emAberto(item) && item.dataHoraProposta ? "Novo horário proposto" : statusLabel(item.status)}</span>
                      </button>
                      );
                    })}
                  </div>
                ))}
                {!eventosVisiveis.length && <div className="zoop-agenda-empty">{avisoVazio}</div>}
              </div>}
            </div>
          )}
          {/* A legenda só aparece quando há atendimentos na tela. */}
          {!error && !carregando && (visao === "mes" ? doPeriodo.length > 0 : !semGrade) && (
            <ul className="zoop-agenda-legenda" aria-label="O que cada cor significa">
              {LEGENDA.map((status) => (
                <li key={status}><i className={`zoop-agenda-cor zoop-agenda-event--${statusTone(status)}`} aria-hidden="true" />{statusLabel(status)}</li>
              ))}
              <li><i className="zoop-agenda-cor zoop-agenda-event--warning has-proposta" aria-hidden="true" /><CalendarClock aria-hidden="true" />Remarcado<span className="zoop-agenda-legenda__extra">&nbsp;(novo horário proposto)</span></li>
              {showCancelled && <li><i className="zoop-agenda-cor zoop-agenda-event--danger" aria-hidden="true" />{statusLabel("CANCELADO")}</li>}
            </ul>
          )}
        </section>

        <aside className="zoop-panel zoop-appointment-detail zoop-reveal" ref={detalhesRef}>
          <div className="zoop-panel__heading"><h2>Detalhes do atendimento</h2><CalendarDays /></div>
          {selected ? (
            <>
              <div className="zoop-appointment-detail__pet"><PetAvatar size="lg" name={selected.pet.nome} photoUrl={selected.pet.fotoUrl} /><div><h3>{selected.pet.nome}</h3><p>{selected.pet.especie} • {selected.pet.raca} • {anos(selected.pet.idade)}</p></div></div>
              <FichaDoPet pet={selected.pet} />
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
              {/* Mesma cor da caixa na agenda (e mesmo texto da tela do tutor): amarelo enquanto o novo horário espera resposta. */}
              <StatusPill tone={tomDoAgendamento(selected)}>{temPropostaAberta(selected) ? "Novo horário proposto" : statusLabel(selected.status)}</StatusPill>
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
              {emAberto(selected) && (
                <button className="zoop-text-button zoop-agenda-conversar" type="button" onClick={() => baixarNaAgenda({
                  id: selected.id,
                  titulo: `${selected.servico || "Atendimento"} — ${selected.pet.nome} (${selected.tutor.nome})`,
                  inicio: parseBackendDate(selected.dataHora),
                  minutos: selected.duracaoMinutos || 30,
                  local: selected.atendimentoDomiciliar ? selected.enderecoAtendimento ?? undefined : undefined,
                  descricao: "Agendado pela Zoop.",
                })}><CalendarPlus /> Adicionar à agenda</button>
              )}
              {actionsFor[selected.status].length > 0 ? (
                <div className="zoop-split-actions">
                  {actionsFor[selected.status].filter((action) => (action.status !== "FINALIZADO" || podeFinalizar(selected))
                    && (action.status !== "NAO_COMPARECEU" || !antesDoHorario(selected))).map((action) => (
                    <button
                      className={action.status === "CANCELADO" ? "zoop-danger-button" : action.status === "NAO_COMPARECEU" ? "zoop-secondary-button" : "zoop-primary-button"}
                      type="button"
                      onClick={() => setPending({ item: selected, ...action })}
                      key={action.status}
                    >
                      {action.status === "CANCELADO" ? <X /> : action.status === "FINALIZADO" ? <CheckCheck /> : action.status === "NAO_COMPARECEU" ? <UserX /> : <Check />} {action.label}
                    </button>
                  ))}
                </div>
              ) : (
                <p className="zoop-booking-hint">{selected.status === "FINALIZADO" ? "Atendimento concluído. O tutor já pode avaliá-lo." : selected.status === "NAO_COMPARECEU" ? "Você registrou que o pet não compareceu." : "Este atendimento foi cancelado."}</p>
              )}
              {selected.status === "CONFIRMADO" && !podeFinalizar(selected) && (
                <p className="zoop-booking-hint zoop-finalizar-hint">
                  {antesDoHorario(selected)
                    ? `Finalizar aparece no dia do atendimento, a partir de ${formatDateTime(selected.dataHora)}.`
                    : "O dia deste atendimento já passou: dá para cancelar ou propor outro horário."}
                </p>
              )}
              {emAberto(selected) && (
                <button className="zoop-secondary-button zoop-propor" type="button" onClick={() => setProposing(selected)}>
                  <CalendarClock /> {selected.dataHoraProposta ? "Alterar o horário proposto" : "Propor outro horário"}
                </button>
              )}
            </>
          ) : (
            <EmptyState title={celular && visao === "semana" ? TEXTOS.dia.livre : TEXTOS[visao].livre} description="Escolha outro período ou aguarde novas solicitações." />
          )}
        </aside>
      </div>

      {pending && (
        <Modal onClose={() => !busy && setPending(null)} labelledBy="status-title">
          <span className="zoop-eyebrow">{pending.label}</span>
          <h2 id="status-title">{pending.status === "NAO_COMPARECEU" ? "Registrar que o pet não compareceu?" : `${pending.label} atendimento?`}</h2>
          <p className="zoop-modal__lead">{pending.item.servico || "Atendimento"} de {pending.item.pet.nome} ({pending.item.tutor.nome}) em {formatDateTime(pending.item.dataHora)}.{pending.status === "NAO_COMPARECEU" && " O tutor é avisado, e a falta fica no histórico dele com você."}</p>
          {pending.item.serie && (pending.status === "CONFIRMADO" || pending.status === "CANCELADO") && (
            <label className="zoop-auth-termos">
              <input type="checkbox" checked={!!pending.serie} onChange={(event) => setPending({ ...pending, serie: event.target.checked })} />
              <span>Aplicar também aos próximos atendimentos semanais desta série</span>
            </label>
          )}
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

/**
 * Visão do mês (semanas inteiras, de segunda a domingo). Cada dia mostra até 3 atendimentos com a cor do status;
 * tocar no número do dia (ou em "+N") abre o dia. No celular os atendimentos viram bolinhas e o dia inteiro é o botão.
 */
function AgendaDoMes({
  inicio,
  fim,
  mes,
  hoje,
  atendimentos,
  selecionado,
  onDia,
  onAtendimento,
}: {
  inicio: Date;
  fim: Date;
  mes: number;
  hoje: Date;
  atendimentos: AgendamentoResponseDto[];
  selecionado: number | null;
  onDia: (dia: Date) => void;
  onAtendimento: (id: number) => void;
}) {
  const dias = useMemo(() => {
    const lista: Date[] = [];
    for (let dia = new Date(inicio); dia <= fim; dia = addDays(dia, 1)) lista.push(dia);
    return lista;
  }, [inicio, fim]);
  const porDia = useMemo(() => {
    const mapa = new Map<string, AgendamentoResponseDto[]>();
    for (const item of atendimentos) {
      const chave = isoDay(parseBackendDate(item.dataHora));
      mapa.set(chave, [...(mapa.get(chave) ?? []), item]);
    }
    return mapa;
  }, [atendimentos]);

  return (
    <div className="zoop-agenda-mes">
      <div className="zoop-agenda-mes__semana" aria-hidden="true">
        {dayNames.map((nome) => <span key={nome}>{nome.slice(0, 3)}</span>)}
      </div>
      <div className="zoop-agenda-mes__dias">
        {dias.map((dia) => {
          const lista = porDia.get(isoDay(dia)) ?? [];
          const quantos = lista.length ? `${lista.length} ${lista.length === 1 ? "atendimento" : "atendimentos"}` : "sem atendimentos";
          return (
            <div className={`zoop-agenda-mes__dia ${dia.getMonth() !== mes ? "is-fora" : ""} ${sameDay(dia, hoje) ? "is-today" : ""}`.trim()} key={isoDay(dia)}>
              <button
                type="button"
                className="zoop-agenda-mes__numero"
                onClick={() => onDia(dia)}
                aria-label={`${capitalize(dia.toLocaleDateString("pt-BR", { weekday: "long", day: "numeric", month: "long" }))}, ${quantos}. Abrir o dia`}
              >
                {dia.getDate()}
              </button>
              {lista.slice(0, 3).map((item) => (
                <button
                  type="button"
                  className={`zoop-agenda-mes__item zoop-agenda-event--${tomDoAgendamento(item)} ${item.status === "CANCELADO" ? "is-cancelled" : ""} ${selecionado === item.id ? "is-selected" : ""} ${emAberto(item) && item.dataHoraProposta ? "has-proposta" : ""}`}
                  onClick={() => onAtendimento(item.id)}
                  data-status={item.status}
                  title={`${formatTime(item.dataHora)} · ${servicoEDuracao(item)} · ${item.pet.nome} (tutor(a): ${item.tutor.nome}) · ${emAberto(item) && item.dataHoraProposta ? "novo horário proposto" : statusLabel(item.status)}`}
                  key={item.id}
                >
                  {emAberto(item) && item.dataHoraProposta && <CalendarClock aria-hidden="true" />}
                  <span>{formatTime(item.dataHora)}</span> {servicoEDuracao(item)}
                </button>
              ))}
              {lista.length > 3 && <button type="button" className="zoop-agenda-mes__mais" onClick={() => onDia(dia)}>+{lista.length - 3} mais</button>}
            </div>
          );
        })}
      </div>
      {!atendimentos.length && <p className="zoop-agenda-mes__vazio">{TEXTOS.mes.vazio}</p>}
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
  // Atendimento que já passou: a data começa em hoje (não dá para propor no passado).
  const [date, setDate] = useState(() => isoDay(anterior ?? (atual.getTime() < Date.now() ? new Date() : atual)));
  const [time, setTime] = useState("");
  const [motivo, setMotivo] = useState(appointment.motivoProposta ?? "");
  // A semana e as datas bloqueadas só vêm no perfil individual do profissional.
  const [agenda, setAgenda] = useState<PrestadorResumo & Partial<PrestadorResponseDto>>(appointment.prestador);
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
    // Com o serviço do atendimento: se você atende serviços diferentes juntos, só contam os do mesmo serviço.
    prestadorService.horariosOcupados(appointment.prestador.id, date, appointment.servico)
      .then((lista) => { if (!cancelado) setOcupados({ dia: date, lista }); })
      .catch(() => { if (!cancelado) setOcupados({ dia: date, lista: [] }); });
    return () => {
      cancelado = true;
    };
  }, [appointment.prestador.id, appointment.servico, date]);

  // Horário próprio do serviço, se ele tiver; senão, a semana de atendimento.
  const agendaDoAtendimento = agendaDoServico(agenda, appointment.servico);
  const [ano, mes, dia] = date.split("-").map(Number);
  const duracao = appointment.duracaoMinutos ?? SLOT_MINUTES;
  const slots = date ? slotsFor(new Date(ano, mes - 1, dia), agendaDoAtendimento, undefined, duracao) : [];
  // Dia sem horários: ou o profissional não atende nele, ou (hoje) os horários dele já passaram.
  const semHorarios = date && slotsFor(new Date(ano, mes - 1, dia), agendaDoAtendimento, new Date(0), duracao).length
    ? "Os horários desse dia já passaram. Escolha outra data."
    : agendaDoAtendimento !== agenda ? `${appointment.servico} não é atendido nesse dia. Escolha outra data.` : "Você não atende nesse dia. Escolha outra data.";
  const horaAtual = isoDay(atual) === date ? hhmm(atual) : null;
  // O horário atual e a proposta anterior são deste mesmo atendimento (podem ser trocados), então não contam como ocupados.
  const deste = (hora: string) => (!!horaAtual && cobre(horaAtual, duracao, hora)) || (!!anterior && isoDay(anterior) === date && cobre(hhmm(anterior), duracao, hora));
  const outros = (ocupados.dia === date ? ocupados.lista : []).filter((hora) => !deste(hora));
  const horaValida = slots.includes(time) && time !== horaAtual && !isTaken(time, outros, duracao);

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    if (!horaValida) {
      setError(slots.length ? "Escolha um dos horários disponíveis." : semHorarios);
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
              const ocupado = ehAtual || isTaken(hora, outros, duracao);
              return <option key={hora} value={hora} disabled={ocupado}>{hora}{ehAtual ? " (horário atual)" : ocupado ? " (ocupado)" : ""}</option>;
            })}
          </select>
        </label>
        {date && slots.length === 0 && <p className="zoop-booking-hint is-wide">{semHorarios}</p>}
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
