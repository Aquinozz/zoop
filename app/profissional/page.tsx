"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { CalendarDays, Check, ChevronRight, Clock, Star, TrendingUp, UserRoundCheck, Users, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { useAuth } from "@/lib/auth";
import { AnimatedNumber, EmptyState, ErrorState, IconBadge, LoadingState, PageIntro, PersonAvatar, StarRating, StatusPill, TiltCard } from "@/components/zoop/ui";
import { agendamentoService, authService, prestadorService } from "@/lib/services";
import { errorMessage, formatRating, formatShortDate, formatTime, initialsOf, parseBackendDate, sameDay, statusLabel, statusTone } from "@/lib/format";
import type { AgendamentoResponseDto, PrestadorResponseDto } from "@/lib/types";

export default function ProfessionalDashboard() {
  const notice = useZoopNotice();
  const { nome } = useAuth();
  const [appointments, setAppointments] = useState<AgendamentoResponseDto[] | null>(null);
  const [profile, setProfile] = useState<PrestadorResponseDto | null>(null);
  const [error, setError] = useState(false);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [now] = useState(() => new Date());

  const load = useCallback(() => {
    agendamentoService.listar().then((data) => { setAppointments(data); setError(false); }).catch(() => setError(true));
  }, []);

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
  const nextWeek = useMemo(() => {
    const limit = now.getTime() + 7 * 86400000;
    return byDate.filter((item) => {
      const time = parseBackendDate(item.dataHora).getTime();
      return item.status === "CONFIRMADO" && time >= now.getTime() && time <= limit;
    }).length;
  }, [byDate, now]);

  async function resolveRequest(id: number, accepted: boolean) {
    setBusyId(id);
    try {
      await agendamentoService.atualizarStatus(id, accepted ? "CONFIRMADO" : "CANCELADO");
      notice(accepted ? "Solicitação aceita e adicionada à agenda." : "Solicitação recusada.");
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível atualizar a solicitação."));
    } finally {
      setBusyId(null);
    }
  }

  const firstName = (nome ?? "").split(/\s+/)[0];
  const rating = profile?.avaliacaoMedia ?? 0;

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title={firstName ? `Olá, ${firstName}!` : "Olá!"}
        description="Aqui está o resumo do seu dia."
        action={<Link className="zoop-primary-button" href="/profissional/agenda"><CalendarDays /> Ver agenda</Link>}
      />

      <section className="zoop-metric-grid zoop-metric-grid--four zoop-reveal">
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarDays /></IconBadge><div><span>Atendimentos hoje</span><strong><AnimatedNumber value={today.length} /></strong><small><TrendingUp /> agenda do dia</small></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Clock /></IconBadge><div><span>Aguardando confirmação</span><strong><AnimatedNumber value={requests.length} /></strong><small>{requests.length ? "Requer atenção" : "Nada pendente"}</small></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Users /></IconBadge><div><span>Confirmados (7 dias)</span><strong><AnimatedNumber value={nextWeek} /></strong><small><TrendingUp /> próximos atendimentos</small></div></TiltCard>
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
              {today.map((appointment, index) => (
                <article className="zoop-schedule-row" key={appointment.id}>
                  <time>{formatTime(appointment.dataHora)}</time>
                  <div><PersonAvatar initials={initialsOf(appointment.pet.nome)} name={appointment.pet.nome} tone={index % 2 ? "gold" : "green"} size="sm" photoUrl={appointment.pet.fotoUrl} /><span><strong>{appointment.pet.nome}</strong><small>Tutor(a): {appointment.tutor.nome}</small></span></div>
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
                <PersonAvatar initials={initialsOf(request.pet.nome)} name={request.pet.nome} tone="gold" photoUrl={request.pet.fotoUrl} />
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
