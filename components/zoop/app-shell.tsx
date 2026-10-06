"use client";

import type { ReactNode } from "react";
import { createContext, useContext, useEffect, useMemo, useRef, useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  Camera,
  ChartColumn,
  CalendarDays,
  ChevronDown,
  ClipboardList,
  Heart,
  History,
  Home,
  LogOut,
  Menu,
  PawPrint,
  Search,
  Star,
  Users,
  X,
} from "lucide-react";

import { ZoopLogo } from "./brand";
import { AutocompleteInput } from "./autocomplete";
import { PhotoEditor } from "./photo-editor";
import { PersonAvatar } from "./ui";
import { dashboardPathFor, useAuth } from "@/lib/auth";
import { errorMessage, formatPrestadorType, initialsOf } from "@/lib/format";
import { authService, usuarioService } from "@/lib/services";
import type { TipoPrestador } from "@/lib/types";

type Role = "tutor" | "professional";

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
];

const professionalNav = [
  { href: "/profissional", label: "Painel", icon: Home },
  { href: "/profissional/agenda", label: "Agenda", icon: CalendarDays },
  { href: "/profissional/clientes", label: "Clientes e pets", icon: Users },
  { href: "/profissional/relatorios", label: "Relatórios", icon: ChartColumn },
  { href: "/profissional/servicos", label: "Perfil e serviços", icon: ClipboardList },
  { href: "/profissional/avaliacoes", label: "Avaliações", icon: Star },
];

export function AppShell({ role, children }: { role: Role; children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { isAuthenticated, isHydrated, user, nome, fotoUrl, signOut, setNome, setFotoUrl, setTutorId, setPrestadorId } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const [accountMenuOpen, setAccountMenuOpen] = useState(false);
  const [notice, setNotice] = useState("");
  const [search, setSearch] = useState("");
  const [prestadorType, setPrestadorType] = useState<TipoPrestador | null>(null);
  const [photoSource, setPhotoSource] = useState<File | null>(null);
  const photoInputRef = useRef<HTMLInputElement>(null);
  const nav = role === "tutor" ? tutorNav : professionalNav;
  const expectedPath = role === "tutor" ? "/tutor" : "/profissional";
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
        if (me.role === "ROLE_TUTOR") setTutorId(me.id);
        if (me.prestadorModelId) setPrestadorId(me.prestadorModelId);
      })
      .catch(() => undefined);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isHydrated, isAuthenticated, allowed]);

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

  function pickProfilePhoto(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    if (!file.type.startsWith("image/")) {
      showNotice("Escolha um arquivo de imagem.");
      return;
    }
    setPhotoSource(file);
  }

  async function saveProfilePhoto(file: File) {
    try {
      const me = await usuarioService.uploadFoto(file);
      setFotoUrl(me.fotoUrl ?? null);
      setPhotoSource(null);
      showNotice("Foto de perfil atualizada.");
    } catch (err) {
      showNotice(errorMessage(err, "Não foi possível enviar a foto."));
      throw err;
    }
  }

  function logout() {
    setAccountMenuOpen(false);
    signOut();
    router.replace("/entrar");
  }

  const identity = useMemo(() => {
    const name = nome ?? "";
    const subtitle = role === "tutor"
      ? "Tutor(a)"
      : user?.role === "ROLE_ADMIN"
        ? "Administrador"
        : formatPrestadorType(prestadorType);
    return { name: name || "Minha conta", subtitle, initials: initialsOf(name), tone: role === "tutor" ? ("rose" as const) : ("teal" as const) };
  }, [nome, role, prestadorType, user]);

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
                    {role === "tutor" ? (
                      <button type="button" role="menuitem" onClick={() => { setAccountMenuOpen(false); photoInputRef.current?.click(); }}>
                        <Camera /><span>{fotoUrl ? "Trocar foto de perfil" : "Adicionar foto de perfil"}</span>
                      </button>
                    ) : (
                      <Link role="menuitem" href="/profissional/servicos" onClick={() => setAccountMenuOpen(false)}>
                        <Camera /><span>Foto e perfil</span>
                      </Link>
                    )}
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
          <nav aria-label={role === "tutor" ? "Área do tutor" : "Área profissional"}>
            {nav.map(({ href, label, icon: Icon }) => {
              const exact = href === "/tutor" || href === "/profissional";
              const active = exact ? pathname === href : pathname.startsWith(href);
              return (
                <Link className={active ? "is-active" : ""} href={href} key={href} onClick={() => setMenuOpen(false)}>
                  <Icon />
                  <span>{label}</span>
                </Link>
              );
            })}
          </nav>
          <div className="zoop-sidebar__divider" />
          <button type="button" onClick={logout}>
            <LogOut /><span>Sair da conta</span>
          </button>
          <div className="zoop-sidebar__brand" aria-hidden="true">
            <Image src="/zoop-symbol-source.png" alt="" width={375} height={404} />
          </div>
        </aside>

        {menuOpen && <button className="zoop-sidebar-backdrop" type="button" aria-label="Fechar menu" onClick={() => setMenuOpen(false)} />}
        <main className="zoop-app-main">{children}</main>
        <input ref={photoInputRef} className="sr-only" type="file" accept="image/*" onChange={pickProfilePhoto} tabIndex={-1} aria-hidden="true" />
        {photoSource && (
          <PhotoEditor
            source={photoSource}
            format="quadrado"
            eyebrow="Minha conta"
            title="Foto de perfil"
            onCancel={() => setPhotoSource(null)}
            onSave={saveProfilePhoto}
          />
        )}
        {notice && <div className="zoop-toast" role="status" aria-live="polite"><PawPrint />{notice}</div>}
      </div>
    </NoticeContext.Provider>
  );
}
