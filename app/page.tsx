"use client";

import { FormEvent, useEffect, useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  ChevronRight,
  MapPin,
  Menu,
  PawPrint,
  Search,
  Star,
  UserRound,
  X,
} from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { AutocompleteInput } from "@/components/zoop/autocomplete";
import { dashboardPathFor, useAuth } from "@/lib/auth";
import { serviceCategories } from "@/lib/categories";
import { prestadorService } from "@/lib/services";
import { formatPrestadorType, formatRating, initialsOf } from "@/lib/format";
import type { PrestadorResponseDto } from "@/lib/types";

export default function Home() {
  const router = useRouter();
  const { isAuthenticated, user } = useAuth();
  const dashboardPath = dashboardPathFor(user?.role);
  const [mobileMenu, setMobileMenu] = useState(false);
  const [search, setSearch] = useState("");
  const [serviceQuery, setServiceQuery] = useState("");
  const [location, setLocation] = useState("");
  const [professionals, setProfessionals] = useState<PrestadorResponseDto[] | null>(null);

  useEffect(() => {
    prestadorService.listarTopAvaliados(3).then(setProfessionals).catch(() => setProfessionals([]));
  }, []);

  function submitTopSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const term = search.trim();
    router.push(term ? `/servicos?q=${encodeURIComponent(term)}` : "/servicos");
  }

  function submitServiceSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const params = new URLSearchParams();
    if (serviceQuery.trim()) params.set("q", serviceQuery.trim());
    if (location.trim()) params.set("local", location.trim());
    router.push(`/servicos?${params.toString()}`);
  }

  return (
    <div className="site-shell">
      <header className="site-header">
        <div className="page-width header-main">
          <a className="official-logo" href="#inicio" aria-label="Zoop — página inicial">
            <Image src="/zoop-logo-source.png" alt="Zoop" width={783} height={453} priority />
          </a>

          <form className="top-search" onSubmit={submitTopSearch} role="search">
            <Search aria-hidden="true" />
            <Input
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="O que você procura para o seu pet?"
              aria-label="Pesquisar serviços e profissionais"
            />
          </form>

          <div className="header-actions">
            <Link href="/servicos?perto=1" aria-label="Profissionais perto de mim">
              <MapPin />
            </Link>
            <button type="button" aria-label="Minha conta" onClick={() => router.push(isAuthenticated ? dashboardPath : "/entrar")}>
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
            <a className="active" href="#inicio" onClick={() => setMobileMenu(false)}>Início</a>
            <Link href="/servicos" onClick={() => setMobileMenu(false)}>Serviços</Link>
            <Link href="/servicos?tipo=CLINICA_VETERINARIA" onClick={() => setMobileMenu(false)}>Clínicas</Link>
            <Link href="/servicos?tipo=VETERINARIO" onClick={() => setMobileMenu(false)}>Veterinários</Link>
            <a href="#cuidados" onClick={() => setMobileMenu(false)}>Cuidados</a>
          </nav>
          <Button className="login-button" onClick={() => router.push(isAuthenticated ? dashboardPath : "/entrar")}>
            {isAuthenticated ? "Minha conta" : "Entrar"}
          </Button>
        </div>
      </header>

      <main>
        <section className="hero page-width" id="inicio">
          <div className="hero-copy">
            <Badge className="hero-eyebrow">Cuidado completo para o seu pet</Badge>
            <h1>
              Conectando quem <strong>ama</strong>,<br />
              com quem <strong>cuida.</strong>
            </h1>
            <p>Serviços e profissionais para cuidar do seu pet em um só lugar.</p>
            <div className="hero-buttons">
              <Button size="lg" onClick={() => router.push("/servicos")}>Encontrar profissionais</Button>
            </div>
          </div>
          <div className="hero-pets" role="img" aria-label="Cachorro e gato juntos">
            <Image src="/hero-pets.png" alt="" width={1536} height={1024} priority aria-hidden="true" />
          </div>
        </section>

        <section className="page-width service-shortcuts" id="servicos" aria-labelledby="service-title">
          <h2 className="sr-only" id="service-title">Serviços para seu pet</h2>
          {serviceCategories.map(({ slug, label, icon: Icon }) => (
            <Link key={slug} className="service-card" href={`/servicos?categoria=${slug}`}>
              <span className="service-icon"><Icon aria-hidden="true" /></span>
              <span>{label}</span>
            </Link>
          ))}
        </section>

        <section className="page-width content-grid">
          <aside className="care-finder" id="encontre-cuidado" aria-labelledby="finder-title">
            <div className="finder-heading">
              <span className="finder-icon"><PawPrint /></span>
              <div>
                <span>Rede Zoop</span>
                <h2 id="finder-title">Encontre cuidado perto de você</h2>
              </div>
            </div>

            <form onSubmit={submitServiceSearch}>
              <label>
                <span>Serviço</span>
                <div className="finder-input"><Search /><AutocompleteInput value={serviceQuery} onValueChange={setServiceQuery} onPick={() => undefined} placeholder="Serviço ou especialidade" aria-label="Serviço ou especialidade" /></div>
              </label>
              <label>
                <span>Localização</span>
                <div className="finder-input"><MapPin /><AutocompleteInput kind="location" value={location} onValueChange={setLocation} onPick={() => undefined} placeholder="Cidade ou bairro" aria-label="Cidade ou bairro" /></div>
              </label>
              <Button type="submit">Buscar</Button>
            </form>

            <div className="professional-list">
              {professionals === null && <p className="professional-list__note">Carregando profissionais...</p>}
              {professionals?.length === 0 && <p className="professional-list__note">Nenhum profissional cadastrado ainda.</p>}
              {professionals?.map((professional) => (
                <Link className="professional-card" key={professional.id} href={`/profissionais/${professional.id}`}>
                  {professional.fotoUrl ? (
                    // eslint-disable-next-line @next/next/no-img-element
                    <img className="professional-avatar professional-avatar--photo" src={professional.fotoUrl} alt="" />
                  ) : (
                    <div className="professional-avatar" aria-hidden="true">{initialsOf(professional.nomePrestador)}</div>
                  )}
                  <div className="professional-main">
                    <h3>{professional.nomePrestador}</h3>
                    <p>{formatPrestadorType(professional.type)}</p>
                    <span><Star fill="currentColor" /> {formatRating(professional.avaliacaoMedia)} <b>•</b> {professional.bairro || professional.cidade || "Local não informado"}</span>
                  </div>
                  <div className="professional-meta">
                    <ChevronRight aria-hidden="true" />
                  </div>
                </Link>
              ))}
            </div>
          </aside>
        </section>

        <section className="care-message page-width" id="cuidados">
          <Image src="/zoop-symbol-source.png" alt="Símbolo Zoop com cachorro e gato" width={375} height={404} />
          <div>
            <span className="section-kicker">Quem ama, cuida</span>
            <h2>Uma rede de confiança para cada fase da vida do seu pet.</h2>
            <p>Descubra profissionais, serviços e conteúdos selecionados para tornar o cuidado mais simples e seguro.</p>
          </div>
          <Button variant="outline" onClick={() => router.push(isAuthenticated ? dashboardPath : "/cadastro")}>{isAuthenticated ? "Ir para minha conta" : "Criar conta grátis"} <ChevronRight /></Button>
        </section>
      </main>

      <footer>
        <div className="page-width footer-content">
          <div>
            <strong>Zoop</strong>
            <p>Conectando quem ama, com quem cuida.</p>
          </div>
          <p>Projeto acadêmico · Salvador, Bahia</p>
        </div>
      </footer>

    </div>
  );
}
