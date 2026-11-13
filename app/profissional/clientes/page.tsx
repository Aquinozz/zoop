"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { CalendarDays, FileHeart, Mail, PawPrint, Search, Users } from "lucide-react";

import { FichaDoPet } from "@/components/zoop/ficha-pet";
import { AnimatedNumber, EmptyState, ErrorState, IconBadge, LoadingState, PageIntro, PersonAvatar, PetAvatar, StatusPill, TiltCard } from "@/components/zoop/ui";
import { isoDay } from "@/lib/agenda";
import { agendamentoService } from "@/lib/services";
import { anos, formatDateTime, formatShortDate, initialsOf, parseBackendDate, statusLabel, statusTone } from "@/lib/format";
import type { AgendamentoResponseDto, PetResponseDto, TutorResponseDto } from "@/lib/types";

type Filter = "Todos" | "Com próximo atendimento" | "Novos";

type Client = {
  key: string;
  tutor: TutorResponseDto;
  pet: PetResponseDto;
  appointments: AgendamentoResponseDto[];
  lastDone: AgendamentoResponseDto | null;
  next: AgendamentoResponseDto | null;
};

export default function ClientsPage() {
  const [appointments, setAppointments] = useState<AgendamentoResponseDto[] | null>(null);
  const [error, setError] = useState(false);
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState<Filter>("Todos");
  const [selectedKey, setSelectedKey] = useState<string | null>(null);
  const [now] = useState(() => Date.now());

  const load = useCallback(() => {
    // Último ano e o que vem pela frente: a lista inteira crescia sem fim (milhares de atendimentos por ano numa clínica).
    // ponytail: agrupado no navegador; com muitos clientes, agrupar no servidor (um item por pet) e paginar.
    const umAnoAtras = new Date();
    umAnoAtras.setFullYear(umAnoAtras.getFullYear() - 1);
    agendamentoService.listar({ de: isoDay(umAnoAtras) }).then((data) => { setAppointments(data); setError(false); }).catch(() => setError(true));
  }, []);

  useEffect(load, [load]);

  const clients = useMemo<Client[]>(() => {
    const grouped = new Map<string, Client>();
    const sorted = [...(appointments ?? [])].sort((a, b) => parseBackendDate(a.dataHora).getTime() - parseBackendDate(b.dataHora).getTime());
    sorted.forEach((item) => {
      const key = `${item.tutor.id}-${item.pet.id}`;
      const client = grouped.get(key) ?? { key, tutor: item.tutor, pet: item.pet, appointments: [], lastDone: null, next: null };
      client.appointments.push(item);
      if (item.status === "FINALIZADO") client.lastDone = item;
      if (!client.next && (item.status === "AGENDADO" || item.status === "CONFIRMADO") && parseBackendDate(item.dataHora).getTime() >= now) {
        client.next = item;
      }
      grouped.set(key, client);
    });
    return Array.from(grouped.values()).sort((a, b) => a.tutor.nome.localeCompare(b.tutor.nome, "pt-BR"));
  }, [appointments, now]);

  const filtered = useMemo(() => clients.filter((client) => {
    const matchesQuery = `${client.tutor.nome} ${client.pet.nome} ${client.pet.especie}`.toLowerCase().includes(query.toLowerCase());
    const matchesFilter =
      filter === "Todos" ||
      (filter === "Com próximo atendimento" ? !!client.next : !client.lastDone);
    return matchesQuery && matchesFilter;
  }), [clients, filter, query]);

  const selected = useMemo(
    () => filtered.find((client) => client.key === selectedKey) ?? filtered[0] ?? null,
    [filtered, selectedKey],
  );

  const tutorsCount = useMemo(() => new Set(clients.map((client) => client.tutor.id)).size, [clients]);
  const upcomingCount = useMemo(() => clients.filter((client) => client.next).length, [clients]);

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Clientes e pets" description="Tutores e pets que agendaram com você no último ano." />

      <div className="zoop-client-tools zoop-reveal">
        <label><Search /><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Buscar tutor ou pet" aria-label="Buscar tutor ou pet" /></label>
        <div className="zoop-segmented-control">{(["Todos", "Com próximo atendimento", "Novos"] as Filter[]).map((item) => <button className={filter === item ? "is-active" : ""} type="button" onClick={() => setFilter(item)} key={item}>{item}</button>)}</div>
      </div>

      <section className="zoop-metric-grid zoop-metric-grid--three zoop-reveal">
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Users /></IconBadge><div><span>Tutores</span><strong><AnimatedNumber value={tutorsCount} /></strong></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><PawPrint /></IconBadge><div><span>Pets atendidos</span><strong><AnimatedNumber value={clients.length} /></strong></div></TiltCard>
        <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarDays /></IconBadge><div><span>Com próximo atendimento</span><strong><AnimatedNumber value={upcomingCount} /></strong></div></TiltCard>
      </section>

      <div className="zoop-clients-layout">
        <section className="zoop-panel zoop-clients-table zoop-reveal">
          {error ? (
            <ErrorState message="Não foi possível carregar seus clientes." onRetry={load} />
          ) : appointments === null ? (
            <LoadingState label="Carregando clientes..." />
          ) : filtered.length ? (
            <>
              <div className="zoop-table-head"><span>Tutor</span><span>Pet</span><span>Espécie</span><span>Último atendimento</span><span>Próximo atendimento</span><span>Situação</span></div>
              {filtered.map((client) => (
                <button className={selected?.key === client.key ? "is-selected" : ""} type="button" onClick={() => setSelectedKey(client.key)} key={client.key}>
                  <span><PersonAvatar initials={initialsOf(client.tutor.nome)} name={client.tutor.nome} tone="rose" size="sm" photoUrl={client.tutor.fotoUrl} />{client.tutor.nome}</span>
                  <span><PersonAvatar initials={initialsOf(client.pet.nome)} name={client.pet.nome} tone="green" size="sm" photoUrl={client.pet.fotoUrl} />{client.pet.nome}</span>
                  <span>{client.pet.especie}</span>
                  <span>{formatShortDate(client.lastDone?.dataHora)}</span>
                  <span>{formatShortDate(client.next?.dataHora)}</span>
                  <StatusPill tone={client.next ? "info" : client.lastDone ? "success" : "neutral"}>{client.next ? "Agendado" : client.lastDone ? "Atendido" : "Novo"}</StatusPill>
                </button>
              ))}
            </>
          ) : (
            <EmptyState
              title={clients.length ? "Nenhum cliente encontrado" : "Nenhum cliente ainda"}
              description={clients.length ? "Tente outro termo ou filtro." : "Os tutores aparecem aqui depois do primeiro agendamento."}
            />
          )}
        </section>

        <aside className="zoop-panel zoop-client-detail zoop-reveal">
          {selected ? (
            <>
              <div className="zoop-client-detail__identity"><PersonAvatar initials={initialsOf(selected.tutor.nome)} name={selected.tutor.nome} tone="rose" size="lg" photoUrl={selected.tutor.fotoUrl} /><div><h2>{selected.tutor.nome}</h2><p><Mail /> {selected.tutor.email}</p></div></div>
              <div className="zoop-client-detail__pet"><PetAvatar size="lg" name={selected.pet.nome} photoUrl={selected.pet.fotoUrl} /><div><h3>{selected.pet.nome}</h3><p>{selected.pet.especie} • {selected.pet.raca} • {anos(selected.pet.idade)}</p></div></div>
              <FichaDoPet pet={selected.pet} />
              <dl>
                <div><dt>Último atendimento</dt><dd>{formatShortDate(selected.lastDone?.dataHora)}</dd></div>
                <div><dt>Próximo atendimento</dt><dd>{formatShortDate(selected.next?.dataHora)}</dd></div>
              </dl>
              <div className="zoop-client-history">
                <strong><FileHeart /> Histórico com você ({selected.appointments.length})</strong>
                {[...selected.appointments].reverse().map((item) => (
                  <div key={item.id}>
                    <span><b>{item.servico || "Atendimento"}</b><small>{formatDateTime(item.dataHora)}</small></span>
                    <StatusPill tone={statusTone(item.status)}>{statusLabel(item.status)}</StatusPill>
                  </div>
                ))}
              </div>
            </>
          ) : (
            <EmptyState title="Selecione um cliente" description="Os detalhes do tutor e do pet aparecem aqui." />
          )}
        </aside>
      </div>
    </div>
  );
}
