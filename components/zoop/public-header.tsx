"use client";

import { useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { MapPin, Menu, Search, UserRound, X } from "lucide-react";

import { Button } from "@/components/ui/button";
import { AutocompleteInput } from "./autocomplete";
import { dashboardPathFor, useAuth } from "@/lib/auth";

const navItems = [
  { href: "/", label: "Início", match: (path: string) => path === "/" },
  { href: "/servicos", label: "Serviços", match: (path: string) => path.startsWith("/servicos") || path.startsWith("/profissionais") },
  { href: "/servicos?tipo=CLINICA_VETERINARIA", label: "Clínicas", match: () => false },
  { href: "/servicos?tipo=VETERINARIO", label: "Veterinários", match: () => false },
  { href: "/#cuidados", label: "Cuidados", match: () => false },
];

/** Header único das páginas públicas (home, busca, perfil do profissional). */
export function PublicHeader() {
  const router = useRouter();
  const pathname = usePathname();
  const { isAuthenticated, user } = useAuth();
  const [query, setQuery] = useState("");
  const [mobileMenu, setMobileMenu] = useState(false);
  const accountPath = isAuthenticated ? dashboardPathFor(user?.role) : "/entrar";

  function search(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const term = query.trim();
    router.push(term ? `/servicos?q=${encodeURIComponent(term)}` : "/servicos");
  }

  return (
    <header className="site-header">
      <div className="page-width header-main">
        <Link className="official-logo" href="/" aria-label="Zoop — página inicial">
          <Image src="/zoop-logo-source.png" alt="Zoop" width={783} height={453} priority />
        </Link>

        <form className="top-search" onSubmit={search} role="search">
          <Search aria-hidden="true" />
          <AutocompleteInput
            value={query}
            onValueChange={setQuery}
            placeholder="O que você procura para o seu pet?"
            aria-label="Pesquisar serviços e profissionais"
          />
        </form>

        <div className="header-actions">
          <Link href="/servicos?perto=1" aria-label="Profissionais perto de mim">
            <MapPin />
          </Link>
          <button type="button" aria-label="Minha conta" onClick={() => router.push(accountPath)}>
            <UserRound />
          </button>
          <button
            type="button"
            className="mobile-menu-button"
            aria-label={mobileMenu ? "Fechar menu" : "Abrir menu"}
            aria-expanded={mobileMenu}
            onClick={() => setMobileMenu((current) => !current)}
          >
            {mobileMenu ? <X /> : <Menu />}
          </button>
        </div>
      </div>

      <div className={`page-width nav-row ${mobileMenu ? "is-open" : ""}`}>
        <nav aria-label="Navegação principal">
          {navItems.map((item) => (
            <Link className={item.match(pathname) ? "active" : ""} href={item.href} onClick={() => setMobileMenu(false)} key={item.label}>
              {item.label}
            </Link>
          ))}
        </nav>
        <Button className="login-button" onClick={() => router.push(accountPath)}>
          {isAuthenticated ? "Minha conta" : "Entrar"}
        </Button>
      </div>
    </header>
  );
}
