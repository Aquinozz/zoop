"use client";

import { FormEvent, useEffect, useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ChevronRight, MapPin, PawPrint, Search, Star } from "lucide-react";

import { PublicHeader } from "@/components/zoop/public-header";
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
  const [serviceQuery, setServiceQuery] = useState("");
  const [location, setLocation] = useState("");
  const [professionals, setProfessionals] = useState<PrestadorResponseDto[] | null>(null);

  useEffect(() => {
    prestadorService.listarTopAvaliados(3).then(setProfessionals).catch(() => setProfessionals([]));
  }, []);

  function submitServiceSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const params = new URLSearchParams();
    if (serviceQuery.trim()) params.set("q", serviceQuery.trim());
    if (location.trim()) params.set("local", location.trim());
    router.push(`/servicos?${params.toString()}`);
  }

  return (
    <div className="site-shell">
      <PublicHeader />

      <main>
        <section className="hero page-width" id="inicio">
          <div className="hero-copy">
            <span className="hero-eyebrow">Cuidado completo para o seu pet</span>
            <h1>
              Conectando quem <strong>ama</strong>,<br />
              com quem <strong>cuida.</strong>
            </h1>
            <p>Serviços e profissionais para cuidar do seu pet em um só lugar.</p>
            <div className="hero-buttons">
              <button type="button" className="btn btn--lg" onClick={() => router.push("/servicos")}>Encontrar profissionais</button>
            </div>
          </div>
          <div className="hero-pets" role="img" aria-label="Cachorro e gato juntos">
            <Image src="/hero-pets.webp" alt="" width={1200} height={800} priority aria-hidden="true" />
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
              <button type="submit" className="btn">Buscar</button>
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
          <Image src="/zoop-symbol.webp" alt="Símbolo Zoop com cachorro e gato" width={375} height={404} />
          <div>
            <span className="section-kicker">Quem ama, cuida</span>
            <h2>Uma rede de confiança para cada fase da vida do seu pet.</h2>
            <p>Descubra profissionais, serviços e conteúdos selecionados para tornar o cuidado mais simples e seguro.</p>
          </div>
          <button type="button" className="btn btn--outline" onClick={() => router.push(isAuthenticated ? dashboardPath : "/cadastro")}>{isAuthenticated ? "Ir para minha conta" : "Criar conta grátis"} <ChevronRight /></button>
        </section>
      </main>

      <footer>
        <div className="page-width footer-content">
          <div>
            <strong>Zoop</strong>
            <p>Conectando quem ama, com quem cuida.</p>
          </div>
          <p>Salvador, Bahia · <Link href="/termos">Termos de uso</Link> · <Link href="/privacidade">Privacidade</Link> · <Link href="/lgpd">LGPD</Link></p>
        </div>
      </footer>

    </div>
  );
}
