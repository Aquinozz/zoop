"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { CalendarDays, ChevronRight, Flag, MessagesSquare, PawPrint, Stethoscope, Users } from "lucide-react";

import { AnimatedNumber, ErrorState, IconBadge, LoadingState, PageIntro, TiltCard } from "@/components/zoop/ui";
import { adminService } from "@/lib/services";
import type { AdminResumo } from "@/lib/types";

export default function AdminDashboard() {
  const [resumo, setResumo] = useState<AdminResumo | null>(null);
  const [erro, setErro] = useState(false);
  const [versao, setVersao] = useState(0);

  useEffect(() => {
    let cancelado = false;
    adminService.resumo()
      .then((dados) => { if (!cancelado) { setResumo(dados); setErro(false); } })
      .catch(() => { if (!cancelado) setErro(true); });
    return () => {
      cancelado = true;
    };
  }, [versao]);

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Painel do" accent="administrador" description="Visão geral da plataforma e atalhos de gestão." action={<Link className="zoop-primary-button" href="/admin/profissionais"><Stethoscope /> Profissionais</Link>} />

      {erro ? (
        <ErrorState message="Não foi possível carregar os números." onRetry={() => setVersao((atual) => atual + 1)} />
      ) : !resumo ? (
        <LoadingState label="Carregando painel..." />
      ) : (
        <>
          <section className="zoop-metric-grid zoop-metric-grid--four zoop-reveal">
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Users /></IconBadge><div><span>Tutores</span><strong><AnimatedNumber value={resumo.tutores} /></strong><small>{resumo.pets} pets cadastrados</small></div></TiltCard>
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Stethoscope /></IconBadge><div><span>Profissionais</span><strong><AnimatedNumber value={resumo.profissionais} /></strong><small>na rede</small></div></TiltCard>
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarDays /></IconBadge><div><span>Agendamentos</span><strong><AnimatedNumber value={resumo.agendamentos} /></strong><small>{resumo.agendamentosAguardando} aguardando confirmação</small></div></TiltCard>
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Flag /></IconBadge><div><span>Denúncias pendentes</span><strong><AnimatedNumber value={resumo.denunciasPendentes} /></strong><small>{resumo.denunciasPendentes ? "Requer atenção" : "Nada pendente"}</small></div></TiltCard>
          </section>

          <section className="zoop-panel zoop-admin-atalhos zoop-reveal">
            <Link href="/admin/profissionais"><Stethoscope /><span><strong>Profissionais</strong><small>Cadastrar um novo profissional e consultar a rede</small></span><ChevronRight /></Link>
            <Link href="/admin/usuarios"><Users /><span><strong>Usuários</strong><small>Buscar tutores, profissionais e administradores</small></span><ChevronRight /></Link>
            <Link href="/comunidade"><MessagesSquare /><span><strong>Comunidade</strong><small>{resumo.publicacoes} publicações; a moderação fica na aba Denúncias</small></span><ChevronRight /></Link>
            <Link href="/servicos"><PawPrint /><span><strong>Busca pública</strong><small>Ver a plataforma como um tutor vê</small></span><ChevronRight /></Link>
          </section>
        </>
      )}
    </div>
  );
}
