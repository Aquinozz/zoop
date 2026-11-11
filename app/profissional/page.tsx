"use client";

import { useCallback, useEffect, useMemo, useRef, useState, type CSSProperties } from "react";
import Link from "next/link";
import { CalendarCheck, CalendarDays, Check, ChevronRight, Clock, Star, UserRoundCheck, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { useAuth } from "@/lib/auth";
import { AnimatedNumber, EmptyState, ErrorState, IconBadge, LoadingState, PageIntro, PetAvatar, PrimeirosPassos, StarRating, StatusPill, TiltCard } from "@/components/zoop/ui";
import { isoDay } from "@/lib/agenda";
import { descreverPeriodo, periodoDoResumo, periodosResumo, type PeriodoResumo } from "@/lib/periodo";
import { agendamentoService, authService, prestadorService } from "@/lib/services";
import { errorMessage, formatRating, formatShortDate, formatTime, parseBackendDate, sameDay, statusLabel, statusTone } from "@/lib/format";
import type { AgendamentoResponseDto, PrestadorResponseDto } from "@/lib/types";

/** Textos do resumo para cada período escolhido no topo do painel. */
const RESUMO: Record<PeriodoResumo, { de: string; quando: string }> = {
  hoje: { de: "do seu dia", quando: "hoje" },
  semana: { de: "da sua semana", quando: "nesta semana" },
  quinzena: { de: "da sua quinzena", quando: "nesta quinzena" },
  mes: { de: "do seu mês", quando: "neste mês" },
};

export default function ProfessionalDashboard() {
  const notice = useZoopNotice();
  const { nome } = useAuth();
  const [appointments, setAppointments] = useState<AgendamentoResponseDto[] | null>(null);
  const [profile, setProfile] = useState<PrestadorResponseDto | null>(null);
  const [error, setError] = useState(false);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [now] = useState(() => new Date());
  const [periodo, setPeriodo] = useState<PeriodoResumo>("hoje");
  const [resumo, setResumo] = useState<AgendamentoResponseDto[] | null>(null);
  const [resumoErro, setResumoErro] = useState(false);
  const pedidoResumo = useRef(0);
  const intervalo = useMemo(() => periodoDoResumo(periodo, now), [periodo, now]);

  // Os cartões do topo contam só o período escolhido. Trocando rápido de período, vale a última resposta pedida.
  // "Hoje" já vem na listagem do painel (de hoje em diante), então não busca de novo.
  const loadResumo = useCallback(() => {
    const pedido = ++pedidoResumo.current;
    if (periodo === "hoje") return;
    agendamentoService
      .listar(intervalo)
      .then((data) => { if (pedido === pedidoResumo.current) { setResumo(data); setResumoErro(false); } })
      .catch(() => { if (pedido === pedidoResumo.current) setResumoErro(true); });
  }, [intervalo, periodo]);

  useEffect(loadResumo, [loadResumo]);

  const load = useCallback(() => {
    // O painel só usa hoje em diante (agenda do dia, pendentes e próximos 7 dias).
    agendamentoService.listar({ de: isoDay(now) }).then((data) => { setAppointments(data); setError(false); }).catch(() => setError(true));
  }, [now]);

  useEffect(() => {
    load();
    authService
      .me()
      .then((me) => (me.prestadorModelId ? prestadorService.buscarPorId(me.id) : null))
      .then(setProfile)
      .catch(() => setProfile(null));
  }, [load]);

  const byDate = useMemo(
    () => [...(appointments ?? [])].sort((a, b) => parseBackendDate(a.dataHora).getTime() - parseBackendDate(b.dataHora).getTime()),
    [appointments],
  );
  const today = useMemo(() => byDate.filter((item) => sameDay(parseBackendDate(item.dataHora), now) && item.status !== "CANCELADO"), [byDate, now]);
  const requests = useMemo(() => byDate.filter((item) => item.status === "AGENDADO"), [byDate]);
  const itensResumo = useMemo(
    () => (periodo === "hoje" ? appointments && appointments.filter((item) => sameDay(parseBackendDate(item.dataHora), now)) : resumo),
    [periodo, appointments, resumo, now],
  );
  const metricas = useMemo(() => {
    const itens = itensResumo ?? [];
    const concluidos = itens.filter((item) => item.status === "FINALIZADO");
    return {
      atendimentos: itens.filter((item) => item.status !== "CANCELADO").length,
      aguardando: itens.filter((item) => item.status === "AGENDADO").length,
      confirmados: itens.filter((item) => item.status === "CONFIRMADO").length,
      concluidos: concluidos.length,
      pessoas: new Set(concluidos.map((item) => item.tutor?.id)).size,
    };
  }, [itensResumo]);

  async function resolveRequest(id: number, accepted: boolean) {
    setBusyId(id);
    try {
      await agendamentoService.atualizarStatus(id, accepted ? "CONFIRMADO" : "CANCELADO");
      notice(accepted ? "Solicitação aceita e adicionada à agenda." : "Solicitação recusada.");
      load();
      loadResumo();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível atualizar a solicitação."));
    } finally {
      setBusyId(null);
    }
  }

  const firstName = (nome ?? "").split(/\s+/)[0];
  const rating = profile?.avaliacaoMedia ?? 0;

  // Sem horários, o profissional aceita pedidos a qualquer hora; sem preço, aparece como "A combinar".
  const passos = profile && [
    { titulo: "Coloque sua foto ou logo", descricao: "Perfis com foto recebem mais visitas.", href: "/profissional/servicos", feito: !!profile.fotoUrl },
    { titulo: "Escreva uma apresentação", descricao: "Conte sua experiência e como você atende.", href: "/profissional/servicos", feito: !!profile.descricao?.trim() },
    { titulo: "Defina seus horários", descricao: "Assim os tutores só pedem horários em que você atende.", href: "/profissional/servicos", feito: !!profile.horarios?.length },
    { titulo: "Informe seus preços", descricao: "Quem mostra o preço aparece no filtro de preço da busca.", href: "/profissional/servicos", feito: !!profile.precos?.length },
  ];

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title={firstName ? `Olá, ${firstName}!` : "Olá!"}
        description={`Aqui está o resumo ${RESUMO[periodo].de}.`}
        action={<Link className="zoop-primary-button" href="/profissional/agenda"><CalendarDays /> Ver agenda</Link>}
      />

      <PrimeirosPassos passos={passos} />

      <div className="zoop-resumo-periodo zoop-reveal">
        <div
          className="zoop-resumo-periodo__opcoes"
          role="group"
          aria-label="Período do resumo"
          style={{ "--indice": periodosResumo.findIndex((item) => item.id === periodo) } as CSSProperties}
        >
          {periodosResumo.map((item) => (
            <button type="button" aria-pressed={periodo === item.id} className={periodo === item.id ? "is-active" : ""} onClick={() => setPeriodo(item.id)} key={item.id}>
              {item.label}
            </button>
          ))}
        </div>
        <span className="zoop-resumo-periodo__datas">{descreverPeriodo(intervalo)}</span>
        {resumoErro && periodo !== "hoje" && <button className="zoop-text-button" type="button" onClick={loadResumo}>Não foi possível atualizar. Tentar de novo</button>}
      </div>

      <section className="zoop-metric-grid zoop-metric-grid--four zoop-resumo-cartoes zoop-reveal" aria-busy={itensResumo === null}>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarDays /></IconBadge><div><span>Atendimentos</span><strong><AnimatedNumber value={metricas.atendimentos} /></strong><small className={metricas.aguardando ? "is-alerta" : ""}>{metricas.aguardando ? `${metricas.aguardando} para confirmar` : RESUMO[periodo].quando}</small></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarCheck /></IconBadge><div><span>Confirmados</span><strong><AnimatedNumber value={metricas.confirmados} /></strong><small>prontos para atender</small></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><UserRoundCheck /></IconBadge><div><span>Pessoas atendidas</span><strong><AnimatedNumber value={metricas.pessoas} /></strong><small>{metricas.concluidos} {metricas.concluidos === 1 ? "atendimento concluído" : "atendimentos concluídos"}</small></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Star /></IconBadge><div><span>Avaliação média</span><strong>{formatRating(rating)}</strong>{rating > 0 ? <StarRating value={rating} /> : <small>Sem avaliações ainda</small>}</div></TiltCard>
      </section>

      <div className="zoop-professional-overview">
        <section className="zoop-panel zoop-schedule-table zoop-reveal">
          <div className="zoop-panel__heading"><div><span className="zoop-eyebrow">Hoje</span><h2>Agenda de hoje</h2></div><Link href="/profissional/agenda">Ver agenda completa <ChevronRight /></Link></div>
          {error ? (
            <ErrorState message="Não foi possível carregar sua agenda." onRetry={load} />
          ) : appointments === null ? (
            <LoadingState label="Carregando agenda..." />
          ) : today.length ? (
            <>
              <div className="zoop-table-head"><span>Horário</span><span>Pet e tutor</span><span>Serviço</span><span>Status</span></div>
              {today.map((appointment) => (
                <article className="zoop-schedule-row" key={appointment.id}>
                  <time>{formatTime(appointment.dataHora)}</time>
                  <div><PetAvatar size="sm" name={appointment.pet.nome} photoUrl={appointment.pet.fotoUrl} /><span><strong>{appointment.pet.nome}</strong><small>Tutor(a): {appointment.tutor.nome}</small></span></div>
                  <p>{appointment.servico || "Atendimento"}</p>
                  <StatusPill tone={statusTone(appointment.status)}>{statusLabel(appointment.status)}</StatusPill>
                </article>
              ))}
            </>
          ) : (
            <EmptyState title="Nenhum atendimento hoje" description="Os atendimentos do dia aparecerão aqui." action={<Link className="zoop-secondary-button" href="/profissional/agenda">Ver agenda completa</Link>} />
          )}
        </section>

        <aside className="zoop-professional-side zoop-reveal">
          <section className="zoop-panel zoop-requests">
            <div className="zoop-panel__heading"><h2>Solicitações pendentes</h2><StatusPill tone={requests.length ? "warning" : "success"}>{requests.length}</StatusPill></div>
            {requests.length ? requests.map((request) => (
              <article key={request.id}>
                <PetAvatar size="sm" name={request.pet.nome} photoUrl={request.pet.fotoUrl} />
                <div>
                  <h3>{request.pet.nome} <span>• Tutor(a): {request.tutor.nome}</span></h3>
                  <p>{request.servico || "Atendimento"}{request.atendimentoDomiciliar ? " · domiciliar" : ""}</p>
                  <small>{formatShortDate(request.dataHora)} • {formatTime(request.dataHora)}</small>
                </div>
                <div>
                  <button type="button" aria-label={`Aceitar solicitação de ${request.pet.nome}`} title="Aceitar" disabled={busyId === request.id} onClick={() => resolveRequest(request.id, true)}><Check /></button>
                  <button type="button" aria-label={`Recusar solicitação de ${request.pet.nome}`} title="Recusar" disabled={busyId === request.id} onClick={() => resolveRequest(request.id, false)}><X /></button>
                </div>
              </article>
            )) : <div className="zoop-requests__empty"><UserRoundCheck /><p>Tudo confirmado por aqui.</p></div>}
          </section>

          <section className="zoop-panel zoop-availability">
            <div className="zoop-panel__heading"><h2>Disponibilidade</h2><Clock /></div>
            <div className="zoop-availability-note"><p>{profile?.horarioFuncionamento ? `Horário informado: ${profile.horarioFuncionamento}` : "Informe seu horário de atendimento no perfil para os tutores saberem quando agendar."}</p></div>
            <Link className="zoop-secondary-button" href="/profissional/servicos">Editar perfil e horário</Link>
          </section>
        </aside>
      </div>
    </div>
  );
}
