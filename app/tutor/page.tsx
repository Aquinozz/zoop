"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import {
  CalendarDays,
  ChevronRight,
  Heart,
  HeartHandshake,
  History,
  MapPin,
  PawPrint,
  ShieldCheck,
  Star,
  Stethoscope,
} from "lucide-react";

import { useAuth } from "@/lib/auth";
import { serviceCategories } from "@/lib/categories";
import { EmptyState, IconBadge, LoadingState, PageIntro, PersonAvatar, PetAvatar, PrimeirosPassos, StatusPill, TiltCard } from "@/components/zoop/ui";
import { agendamentoService, favoritoService, petService, prestadorService } from "@/lib/services";
import { anos, formatDateTime, formatPrestadorType, formatRating, initialsOf, parseBackendDate, placeOf, statusLabel, statusTone } from "@/lib/format";
import type { AgendamentoResponseDto, PetResponseDto, PrestadorResponseDto } from "@/lib/types";

const tones = ["teal", "gold", "rose", "green"] as const;

/** Cartão compacto de profissional (favoritos e mais bem avaliados). */
function miniCard(professional: PrestadorResponseDto, index: number) {
  return (
    <TiltCard className="zoop-professional-mini" key={professional.id}>
      <PersonAvatar initials={initialsOf(professional.nomePrestador)} name={professional.nomePrestador} tone={tones[index % tones.length]} size="lg" photoUrl={professional.fotoUrl} />
      <div>
        <h3>{professional.nomePrestador}</h3>
        <p>{formatPrestadorType(professional.type)}</p>
        <span><Star fill="currentColor" /> {formatRating(professional.avaliacaoMedia)} <b>•</b> <MapPin /> {placeOf(professional)}</span>
      </div>
      <div className="zoop-professional-mini__meta">
        <Link className="zoop-text-button" href={`/profissionais/${professional.id}`}>Ver perfil <ChevronRight /></Link>
      </div>
    </TiltCard>
  );
}

export default function TutorDashboard() {
  const { nome, fotoUrl } = useAuth();
  const [pets, setPets] = useState<PetResponseDto[] | null>(null);
  const [appointments, setAppointments] = useState<AgendamentoResponseDto[] | null>(null);
  const [topRated, setTopRated] = useState<PrestadorResponseDto[]>([]);
  const [favoritos, setFavoritos] = useState<PrestadorResponseDto[]>([]);
  const [now] = useState(() => Date.now());

  useEffect(() => {
    petService.listar().then(setPets).catch(() => setPets([]));
    agendamentoService.listar().then(setAppointments).catch(() => setAppointments([]));
    prestadorService.listarTopAvaliados(3).then(setTopRated).catch(() => setTopRated([]));
    favoritoService.listar().then(setFavoritos).catch(() => setFavoritos([]));
  }, []);

  const pet = pets?.[0] ?? null;
  const upcoming = (appointments ?? [])
    .filter((item) => (item.status === "AGENDADO" || item.status === "CONFIRMADO") && parseBackendDate(item.dataHora).getTime() >= now)
    .sort((a, b) => parseBackendDate(a.dataHora).getTime() - parseBackendDate(b.dataHora).getTime());
  const nextAppointment = upcoming[0] ?? null;
  const completed = (appointments ?? []).filter((item) => item.status === "FINALIZADO").length;
  const firstName = (nome ?? "").split(/\s+/)[0];
  const passos = pets === null || appointments === null ? null : [
    { titulo: "Cadastre seu pet", descricao: "Nome, raça e foto: o profissional sabe quem vai atender.", href: "/tutor/pets", feito: pets.length > 0 },
    { titulo: "Agende o primeiro atendimento", descricao: "Encontre um profissional perto de você e escolha o horário.", href: "/servicos", feito: appointments.length > 0 },
    { titulo: "Coloque uma foto no perfil", descricao: "Ajuda o profissional a reconhecer você.", href: "/comunidade/perfil/me", feito: !!fotoUrl },
  ];

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title={firstName ? "Olá," : "Olá!"} accent={firstName ? `${firstName}!` : undefined} description={pet ? `Como está ${pet.nome} hoje?` : "Acompanhe os cuidados do seu pet."} />

      <PrimeirosPassos passos={passos} />

      <section className="zoop-tutor-overview">
        <TiltCard className="zoop-panel zoop-next-appointment zoop-reveal">
          <div className="zoop-panel__dark-title"><CalendarDays /> Próximo atendimento</div>
          {appointments === null ? (
            <LoadingState />
          ) : nextAppointment ? (
            <div className="zoop-next-appointment__body">
              <IconBadge><Stethoscope /></IconBadge>
              <div>
                <h2>{nextAppointment.servico || "Atendimento"}</h2>
                <p><CalendarDays /> {formatDateTime(nextAppointment.dataHora)}</p>
                <p><Stethoscope /> {nextAppointment.prestador.nomePrestador} · {nextAppointment.pet.nome}</p>
                <StatusPill tone={statusTone(nextAppointment.status)}>{statusLabel(nextAppointment.status)}</StatusPill>
              </div>
            </div>
          ) : (
            <div className="zoop-next-appointment__body">
              <IconBadge><CalendarDays /></IconBadge>
              <div>
                <h2>Nenhum atendimento agendado</h2>
                <p>Explore os profissionais da rede Zoop.</p>
              </div>
            </div>
          )}
          <Link className="zoop-primary-button" href={nextAppointment ? "/tutor/agendamentos" : "/servicos"}>{nextAppointment ? "Ver agendamentos" : "Encontrar profissionais"} <ChevronRight /></Link>
        </TiltCard>

        <TiltCard className="zoop-panel zoop-pet-summary zoop-reveal">
          <PetAvatar size="hero" name={pet?.nome} photoUrl={pet?.fotoUrl} />
          <div>
            <span className="zoop-eyebrow">Meu pet</span>
            <h2>{pets === null ? "Carregando..." : pet?.nome ?? "Nenhum pet ainda"}</h2>
            <p>{pet ? `${pet.raca} • ${anos(pet.idade)}${pets && pets.length > 1 ? ` · +${pets.length - 1} pet(s)` : ""}` : "Cadastre um pet para agendar serviços."}</p>
            <Link className="zoop-secondary-button" href="/tutor/pets"><PawPrint /> {pet ? "Ver meus pets" : "Cadastrar pet"}</Link>
          </div>
        </TiltCard>

        <TiltCard className="zoop-panel zoop-reminders zoop-reveal">
          <div className="zoop-panel__heading"><h2>Resumo</h2><History /></div>
          <div className="zoop-reminder-item">
            <IconBadge><CalendarDays /></IconBadge>
            <div><strong>{upcoming.length} {upcoming.length === 1 ? "atendimento futuro" : "atendimentos futuros"}</strong><span>Agendados ou confirmados.</span></div>
          </div>
          <div className="zoop-reminder-item">
            <IconBadge><Star /></IconBadge>
            <div><strong>{completed} {completed === 1 ? "atendimento concluído" : "atendimentos concluídos"}</strong><span>Avalie os profissionais no histórico.</span></div>
          </div>
          <Link className="zoop-secondary-button" href="/tutor/historico">Ver histórico</Link>
        </TiltCard>
      </section>

      <section className="zoop-panel zoop-quick-services zoop-reveal">
        <div className="zoop-panel__heading"><div><span className="zoop-eyebrow">Atalhos</span><h2>Serviços rápidos</h2></div><HeartHandshake /></div>
        <div className="zoop-quick-services__grid">
          {serviceCategories.slice(0, 4).map(({ label, icon: Icon, slug }) => (
            <Link href={`/servicos?categoria=${slug}`} key={slug}>
              <IconBadge><Icon /></IconBadge><span>{label}</span><ChevronRight />
            </Link>
          ))}
        </div>
      </section>

      {favoritos.length > 0 && (
        <section className="zoop-panel zoop-nearby zoop-reveal">
          <div className="zoop-panel__heading">
            <div><span className="zoop-eyebrow">Para agendar de novo</span><h2>Seus favoritos</h2></div>
            <Heart />
          </div>
          <div className="zoop-nearby__grid">{favoritos.map(miniCard)}</div>
        </section>
      )}

      <section className="zoop-panel zoop-nearby zoop-reveal">
        <div className="zoop-panel__heading">
          <div><span className="zoop-eyebrow">Rede Zoop</span><h2>Mais bem avaliados</h2></div>
          <Link href="/servicos">Ver todos <ChevronRight /></Link>
        </div>
        {topRated.length ? (
          <div className="zoop-nearby__grid">{topRated.map(miniCard)}</div>
        ) : (
          <EmptyState title="Nenhum profissional por aqui ainda" description="Novos profissionais da rede Zoop aparecerão aqui." />
        )}
      </section>

      <section className="zoop-trust-strip zoop-reveal">
        <span><PawPrint /> Profissionais verificados</span>
        <span><ShieldCheck /> Agendamento direto com o profissional</span>
      </section>
    </div>
  );
}