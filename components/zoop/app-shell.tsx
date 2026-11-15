"use client";

import type { ReactNode } from "react";
import { createContext, useContext, useEffect, useMemo, useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  ChartColumn,
  CreditCard,
  CalendarDays,
  ChevronDown,
  ClipboardList,
  Heart,
  History,
  Home,
  LogOut,
  Megaphone,
  Menu,
  MessageCircle,
  MessagesSquare,
  PawPrint,
  Search,
  ShieldCheck,
  Star,
  UserRound,
  Users,
  X,
} from "lucide-react";

import { ZoopLogo } from "./brand";
import { AutocompleteInput } from "./autocomplete";
import { Notificacoes } from "./notificacoes";
import { PersonAvatar } from "./ui";
import { dashboardPathFor, useAuth } from "@/lib/auth";
import { formatPrestadorType, initialsOf } from "@/lib/format";
import { authService, notificacaoService } from "@/lib/services";
import type { TipoPrestador } from "@/lib/types";

type Role = "tutor" | "professional" | "admin";

const painelDe: Record<Role, string> = { tutor: "/tutor", professional: "/profissional", admin: "/admin" };

const NoticeContext = createContext<(message: string) => void>(() => undefined);

export function useZoopNotice() {
  return useContext(NoticeContext);
}

const tutorNav = [
  { href: "/tutor", label: "Início", icon: Home },
  { href: "/tutor/pets", label: "Meus pets", icon: PawPrint },
  { href: "/tutor/agendamentos", label: "Agendamentos", icon: CalendarDays },
  { href: "/servicos", label: "Explorar serviços", icon: Heart },
  { href: "/tutor/historico", label: "Histórico", icon: History },
  { href: "/mensagens", label: "Mensagens", icon: MessageCircle },
  { href: "/comunidade", label: "Comunidade", icon: MessagesSquare },
];

const professionalNav = [
  { href: "/profissional", label: "Painel", icon: Home },
  { href: "/profissional/agenda", label: "Agenda", icon: CalendarDays },
  { href: "/profissional/clientes", label: "Clientes e pets", icon: Users },
  { href: "/profissional/relatorios", label: "Relatórios", icon: ChartColumn },
  { href: "/profissional/servicos", label: "Perfil e serviços", icon: ClipboardList },
  { href: "/profissional/avaliacoes", label: "Avaliações", icon: Star },
  { href: "/mensagens", label: "Mensagens", icon: MessageCircle },
  { href: "/profissional/assinatura", label: "Assinatura", icon: CreditCard },
  { href: "/comunidade", label: "Comunidade", icon: MessagesSquare },
];

const adminNav = [
  { href: "/admin", label: "Painel", icon: Home },
  { href: "/admin/profissionais", label: "Profissionais", icon: ClipboardList },
  { href: "/admin/usuarios", label: "Usuários", icon: Users },
  { href: "/admin/avisos", label: "Avisos", icon: Megaphone },
  { href: "/comunidade", label: "Comunidade", icon: MessagesSquare },
];

const navs = { tutor: tutorNav, professional: professionalNav, admin: adminNav };

const TELA_ASSINATURA = "/profissional/assinatura";
/** Telas que o profissional sem mensalidade em dia ainda abre: pagar ou excluir a conta. */
const liberadaSemAssinatura = (pathname: string) => pathname === TELA_ASSINATURA || pathname === "/conta";

/** Painel das rotas comuns a mais de um papel: o menu lateral segue o papel de quem está logado. */
export function AppShellPorPapel({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const painel = dashboardPathFor(user?.role);
  return <AppShell role={painel === "/tutor" ? "tutor" : painel === "/admin" ? "admin" : "professional"}>{children}</AppShell>;
}

export function AppShell({ role, children }: { role: Role; children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { isAuthenticated, isHydrated, user, nome, fotoUrl, signOut, setNome, setFotoUrl, setTutorId, setPrestadorId } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const [accountMenuOpen, setAccountMenuOpen] = useState(false);
  const [notice, setNotice] = useState("");
  const [search, setSearch] = useState("");
  const [prestadorType, setPrestadorType] = useState<TipoPrestador | null>(null);
  const [naoLidas, setNaoLidas] = useState(0);
  const [notificacoesNaoLidas, setNotificacoesNaoLidas] = useState(0);
  const [assinaturaEmDia, setAssinaturaEmDia] = useState(true);
  const expectedPath = painelDe[role];
  const allowed = !!user && dashboardPathFor(user.role) === expectedPath;

  useEffect(() => {
    if (!isHydrated) return;
    if (!isAuthenticated) router.replace("/entrar");
    else if (user && !allowed) router.replace(dashboardPathFor(user.role));
  }, [isHydrated, isAuthenticated, user, allowed, router]);

  // Atualiza nome, foto e ids a partir do backend (os dados em cache podem estar desatualizados).
  useEffect(() => {
    if (!isHydrated || !isAuthenticated || !allowed) return;
    authService
      .me()
      .then((me) => {
        setNome(me.nome);
        setFotoUrl(me.fotoUrl ?? null);
        setPrestadorType(me.type ?? null);
        setAssinaturaEmDia(me.assinaturaEmDia !== false);
        if (me.role === "ROLE_TUTOR") setTutorId(me.id);
        if (me.prestadorModelId) setPrestadorId(me.prestadorModelId);
      })
      .catch(() => undefined);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isHydrated, isAuthenticated, allowed]);

  // Mensalidade em atraso (ou ainda não assinada): o profissional só vê a tela de assinatura e a de excluir a conta.
  const bloqueado = role === "professional" && !assinaturaEmDia;
  const nav = bloqueado ? navs.professional.filter((item) => item.href === TELA_ASSINATURA) : navs[role];
  useEffect(() => {
    if (bloqueado && !liberadaSemAssinatura(pathname)) router.replace(TELA_ASSINATURA);
  }, [bloqueado, pathname, router]);

  // Selo de mensagens não lidas: consulta leve a cada 30 s, ao trocar de página e quando o chat avisa que leu.
  // Junto com o sino de notificações, numa chamada só (eram duas a cada 30 s por usuário logado).
  useEffect(() => {
    if (!isHydrated || !isAuthenticated || !allowed) return;
    let cancelado = false;
    const consultar = () => {
      if (document.hidden) return;
      notificacaoService.contadores().then((total) => {
        if (cancelado) return;
        setNaoLidas(total.mensagens);
        setNotificacoesNaoLidas(total.notificacoes);
      }).catch(() => undefined);
    };
    consultar();
    const timer = window.setInterval(consultar, 30000);
    window.addEventListener("zoop:chat-lido", consultar);
    return () => {
      cancelado = true;
      window.clearInterval(timer);
      window.removeEventListener("zoop:chat-lido", consultar);
    };
  }, [isHydrated, isAuthenticated, allowed, pathname]);

  function showNotice(message: string) {
    setNotice(message);
    window.setTimeout(() => setNotice(""), 3000);
  }

  function submitSearch(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!search.trim()) {
      showNotice("Digite um nome, serviço ou especialidade.");
      return;
    }
    router.push(`/servicos?q=${encodeURIComponent(search.trim())}`);
  }

  function logout() {
    setAccountMenuOpen(false);
    signOut();
    router.replace("/entrar");
  }

  const identity = useMemo(() => {
    const name = nome ?? "";
    const subtitle = role === "tutor" ? "Tutor(a)" : role === "admin" ? "Administrador" : formatPrestadorType(prestadorType);
    return { name: name || "Minha conta", subtitle, initials: initialsOf(name), tone: role === "tutor" ? ("rose" as const) : ("teal" as const) };
  }, [nome, role, prestadorType]);

  if (!isHydrated || !isAuthenticated || !allowed) {
    return (
      <div className="zoop-dashboard-loading" role="status" aria-live="polite">
        <span className="zoop-dashboard-loading__spinner" aria-hidden="true" />
        Carregando...
      </div>
    );
  }

  return (
    <NoticeContext.Provider value={showNotice}>
      <div className="zoop-dashboard is-mounted">
        <header className="zoop-app-header">
          <ZoopLogo compact />
          <form className="zoop-app-search" onSubmit={submitSearch} role="search">
            <Search />
            <AutocompleteInput value={search} onValueChange={setSearch} placeholder="O que você procura para o seu pet?" aria-label="Pesquisar na Zoop" />
          </form>
          <div className="zoop-app-account">
            <Notificacoes naoLidas={notificacoesNaoLidas} onLidas={() => setNotificacoesNaoLidas(0)} />
            <div className="zoop-account-menu-wrap">
              <button
                className="zoop-account-copy"
                type="button"
                aria-haspopup="menu"
                aria-expanded={accountMenuOpen}
                onClick={() => setAccountMenuOpen((value) => !value)}
              >
                <PersonAvatar initials={identity.initials} name={identity.name} tone={identity.tone} photoUrl={fotoUrl} />
                <span><strong>{identity.name}</strong><small>{identity.subtitle}</small></span>
                <ChevronDown />
              </button>
              {accountMenuOpen && (
                <>
                  <button className="zoop-account-menu-backdrop" type="button" aria-label="Fechar menu" onClick={() => setAccountMenuOpen(false)} />
                  <div className="zoop-account-menu" role="menu">
                    {/* Profissionais editam foto e apresentação no perfil profissional; os demais, no perfil da comunidade. */}
                    <Link role="menuitem" href={user?.role === "ROLE_PROFISSIONAL" ? "/profissional/servicos" : "/comunidade/perfil/me"} onClick={() => setAccountMenuOpen(false)}>
                      <UserRound /><span>Meu perfil</span>
                    </Link>
                    <Link role="menuitem" href="/conta" onClick={() => setAccountMenuOpen(false)}>
                      <ShieldCheck /><span>Privacidade e conta</span>
                    </Link>
                    <button
                      type="button"
                      role="menuitem"
                      onClick={logout}
                    >
                      <LogOut /><span>Sair da conta</span>
                    </button>
                  </div>
                </>
              )}
            </div>
            <button className="zoop-mobile-toggle" type="button" onClick={() => setMenuOpen((value) => !value)} aria-label={menuOpen ? "Fechar menu" : "Abrir menu"}>
              {menuOpen ? <X /> : <Menu />}
            </button>
          </div>
        </header>

        <aside className={`zoop-sidebar ${menuOpen ? "is-open" : ""}`}>
          <nav aria-label={role === "tutor" ? "Área do tutor" : role === "admin" ? "Área do administrador" : "Área profissional"}>
            {nav.map(({ href, label, icon: Icon }) => {
              const exact = href === painelDe[role];
              const active = exact ? pathname === href : pathname.startsWith(href);
              return (
                <Link className={active ? "is-active" : ""} href={href} key={href} onClick={() => setMenuOpen(false)}>
                  <Icon />
                  <span>{label}</span>
                  {href === "/mensagens" && naoLidas > 0 && <b className="zoop-nav-badge" aria-label={`${naoLidas} não lidas`}>{naoLidas > 99 ? "99+" : naoLidas}</b>}
                </Link>
              );
            })}
          </nav>
          <div className="zoop-sidebar__divider" />
          <button type="button" onClick={logout}>
            <LogOut /><span>Sair da conta</span>
          </button>
          <div className="zoop-sidebar__brand" aria-hidden="true">
            <Image src="/zoop-symbol.webp" alt="" width={375} height={404} />
          </div>
        </aside>

        {menuOpen && <button className="zoop-sidebar-backdrop" type="button" aria-label="Fechar menu" onClick={() => setMenuOpen(false)} />}
        <main className="zoop-app-main">{bloqueado && !liberadaSemAssinatura(pathname) ? null : children}</main>
        {notice && <div className="zoop-toast" role="status" aria-live="polite"><PawPrint />{notice}</div>}
      </div>
    </NoticeContext.Provider>
  );
}
