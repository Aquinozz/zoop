"use client";

import { Suspense, useCallback, useEffect, useMemo, useState, useSyncExternalStore } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { LocateFixed, MapPin, Search, SlidersHorizontal, Star, X } from "lucide-react";

import { AutocompleteInput } from "@/components/zoop/autocomplete";
import { PublicShell } from "@/components/zoop/public-header";
import { EmptyState, ErrorState, LoadingState, PersonAvatar } from "@/components/zoop/ui";
import { prestadorService } from "@/lib/services";
import { serviceCategories } from "@/lib/categories";
import { formatPrestadorType, formatPreco, formatRating, initialsOf, placeOf, splitServicos } from "@/lib/format";
import { loadLocais, type Suggestion } from "@/lib/search-index";
import type { LocalDto, Pagina, PrestadorResponseDto } from "@/lib/types";

const tones = ["teal", "rose", "gold", "green"] as const;
const RAIO_KM = 30;
const PAGE_SIZE = 10;
const DEBOUNCE_MS = 300;

type Sort = "relevancia" | "avaliacao" | "distancia" | "nome" | "preco";

/** Faixas do filtro de preço, pelo serviço mais barato do profissional. */
const PRECOS_MAXIMOS = [50, 100, 200];

const km = (valor: number) => `${valor.toFixed(1).replace(".", ",")} km`;
/** "8 min", "1 h" ou "1 h 15 min". */
function duracao(minutos: number) {
  const horas = Math.floor(minutos / 60);
  const resto = minutos % 60;
  if (!horas) return `${resto} min`;
  return resto ? `${horas} h ${resto} min` : `${horas} h`;
}

function normalize(value: string) {
  return value.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();
}

/** Devolve o valor só depois de uma pausa na digitação, para não consultar o servidor a cada tecla. */
function useDebounced(value: string) {
  const [debounced, setDebounced] = useState(value);
  useEffect(() => {
    const timer = window.setTimeout(() => setDebounced(value), DEBOUNCE_MS);
    return () => window.clearTimeout(timer);
  }, [value]);
  return debounced;
}

type Loaded = { key: string; data: Pagina<PrestadorResponseDto> | null; error: boolean };

function categoryFromParams(params: URLSearchParams) {
  const slug = params.get("categoria");
  const tipo = params.get("tipo");
  if (slug && serviceCategories.some((category) => category.slug === slug)) return slug;
  if (tipo) return serviceCategories.find((category) => category.types.includes(tipo as never))?.slug ?? "";
  return "";
}

function DiscoveryTitle() {
  return <div><span className="zoop-eyebrow">Rede verificada</span><h1>Encontre o cuidado <strong>ideal</strong></h1><p>Profissionais e serviços para o seu pet.</p></div>;
}

/** Título já vem do servidor; a lista e os filtros aparecem quando a página está ativa no navegador. */
function ServicesFallback() {
  return (
    <div className="zoop-discovery">
      <header className="zoop-discovery__intro"><DiscoveryTitle /></header>
      <LoadingState label="Carregando profissionais..." />
    </div>
  );
}

function ServicesContent() {
  const params = useSearchParams();
  const [nearby, setNearby] = useState<PrestadorResponseDto[] | null>(null);
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const [page, setPage] = useState({ key: "", index: 0 });
  const [reload, setReload] = useState(0);
  const [locais, setLocais] = useState<LocalDto[]>([]);
  const [query, setQuery] = useState(params.get("q") ?? "");
  const [location, setLocation] = useState(params.get("local") ?? "");
  const [category, setCategory] = useState(categoryFromParams(params));
  const [bairros, setBairros] = useState<string[]>([]);
  const [rating, setRating] = useState(0);
  const [precoMax, setPrecoMax] = useState(0);
  // yyyy-MM-dd do dia em que o profissional precisa atender; vazio = qualquer dia.
  const [dia, setDia] = useState("");
  // No celular os filtros ficam recolhidos para a lista aparecer logo abaixo da busca.
  const [filtrosAbertos, setFiltrosAbertos] = useState(false);
  const [sort, setSort] = useState<Sort>("relevancia");
  const [locating, setLocating] = useState(false);
  const [geoError, setGeoError] = useState("");

  // Mantém os filtros sincronizados quando a URL muda (links do header, atalhos etc.).
  useEffect(() => {
    /* eslint-disable react-hooks/set-state-in-effect */
    setQuery(params.get("q") ?? "");
    setLocation(params.get("local") ?? "");
    setCategory(categoryFromParams(params));
    /* eslint-enable react-hooks/set-state-in-effect */
  }, [params]);

  useEffect(() => {
    loadLocais().then(setLocais).catch(() => setLocais([]));
  }, []);

  // Só dispara callbacks assíncronos, então pode ser chamada direto de um efeito.
  const requestNearby = useCallback(() => {
    navigator.geolocation.getCurrentPosition(
      (position) => {
        prestadorService
          .listarProximos(position.coords.latitude, position.coords.longitude, RAIO_KM)
          .then((list) => {
            setNearby(list);
            setSort("distancia");
            setGeoError("");
          })
          .catch(() => setGeoError("Não foi possível buscar profissionais próximos."))
          .finally(() => setLocating(false));
      },
      () => {
        setLocating(false);
        setGeoError("Permita o acesso à localização para ver profissionais perto de você.");
      },
      { enableHighAccuracy: false, timeout: 10000 },
    );
  }, []);

  const geoSupported = typeof navigator !== "undefined" && "geolocation" in navigator;

  function locateMe() {
    if (!geoSupported) {
      setGeoError("Seu navegador não permite obter a localização.");
      return;
    }
    setGeoError("");
    setLocating(true);
    requestNearby();
  }

  useEffect(() => {
    if (params.get("perto") === "1" && "geolocation" in navigator) requestNearby();
  }, [params, requestNearby]);

  function stopNearby() {
    setNearby(null);
    if (sort === "distancia") setSort("relevancia");
  }

  const debouncedQuery = useDebounced(query);
  const debouncedLocation = useDebounced(location);

  // Busca no servidor: filtros + página. Em "perto de mim" a lista (limitada pelo raio) é filtrada no cliente.
  const filters = useMemo(() => ({
    q: debouncedQuery.trim(),
    local: debouncedLocation.trim(),
    tipos: serviceCategories.find((item) => item.slug === category)?.types,
    bairros,
    notaMin: rating,
    precoMax,
    dia: dia || undefined,
    ordem: sort === "distancia" ? ("relevancia" as const) : sort,
  }), [bairros, category, debouncedLocation, debouncedQuery, dia, precoMax, rating, sort]);
  const filterKey = JSON.stringify(filters);
  // Mudou algum filtro: volta para a primeira página.
  const pageIndex = page.key === filterKey ? page.index : 0;
  const requestKey = `${filterKey}|${pageIndex}|${reload}`;

  useEffect(() => {
    if (nearby) return;
    let cancelled = false;
    prestadorService
      .buscar({ ...filters, page: pageIndex, size: PAGE_SIZE })
      .then((data) => { if (!cancelled) setLoaded({ key: requestKey, data, error: false }); })
      .catch(() => { if (!cancelled) setLoaded({ key: requestKey, data: null, error: true }); });
    return () => { cancelled = true; };
  }, [filters, nearby, pageIndex, requestKey]);

  const loading = !nearby && loaded?.key !== requestKey;
  const error = !nearby && !loading && !!loaded?.error;

  const availableBairros = useMemo(() => {
    const names = nearby ? nearby.map((item) => item.bairro) : locais.map((item) => item.bairro);
    return Array.from(new Set(names.map((name) => name?.trim()).filter(Boolean) as string[])).sort((a, b) => a.localeCompare(b, "pt-BR"));
  }, [locais, nearby]);

  const nearbyVisible = useMemo(() => {
    if (!nearby) return [];
    const activeCategory = serviceCategories.find((item) => item.slug === category);
    const terms = normalize(query.trim()).split(/\s+/).filter(Boolean);
    const place = normalize(location.trim());
    const filtered = nearby.filter((item) => {
      const haystack = normalize(`${item.nomePrestador} ${formatPrestadorType(item.type)} ${item.servicos ?? ""} ${item.descricao ?? ""}`);
      const placeText = normalize(`${item.bairro ?? ""} ${item.cidade ?? ""}`);
      return (
        terms.every((term) => haystack.includes(term)) &&
        (!place || place.split(/[,\s]+/).filter((part) => part.length > 2).some((part) => placeText.includes(part))) &&
        (!activeCategory || activeCategory.types.includes(item.type)) &&
        (!bairros.length || (item.bairro && bairros.includes(item.bairro.trim()))) &&
        (item.avaliacaoMedia ?? 0) >= rating &&
        (!precoMax || (item.precoMinimo != null && item.precoMinimo <= precoMax))
      );
    });
    const sorted = [...filtered];
    if (sort === "avaliacao") sorted.sort((a, b) => (b.avaliacaoMedia ?? 0) - (a.avaliacaoMedia ?? 0));
    // Pelo tempo de carro quando houver; quem ficou sem tempo vem depois, pela distância.
    if (sort === "distancia") sorted.sort((a, b) => (a.tempoCarroMin ?? Infinity) - (b.tempoCarroMin ?? Infinity) || (a.distanciaKm ?? Infinity) - (b.distanciaKm ?? Infinity));
    if (sort === "nome") sorted.sort((a, b) => a.nomePrestador.localeCompare(b.nomePrestador, "pt-BR"));
    if (sort === "preco") sorted.sort((a, b) => (a.precoMinimo ?? Infinity) - (b.precoMinimo ?? Infinity));
    return sorted;
  }, [bairros, category, location, nearby, precoMax, query, rating, sort]);

  const result = !nearby && loaded?.key === requestKey ? loaded.data : null;
  const visible = nearby ? nearbyVisible : result?.itens ?? [];
  const total = nearby ? nearbyVisible.length : result?.total ?? 0;
  const totalPages = nearby ? 1 : result?.totalPaginas ?? 1;

  function goToPage(index: number) {
    setPage({ key: filterKey, index });
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  // Categoria escolhida no autocomplete vira filtro de categoria, não texto de busca.
  function pickSearch(suggestion: Suggestion) {
    if (suggestion.type !== "categoria") return;
    const match = serviceCategories.find((item) => item.label === suggestion.label);
    if (match) {
      setCategory(match.slug);
      setQuery("");
    }
  }

  const filtrosAtivos = (category ? 1 : 0) + bairros.length + (rating ? 1 : 0) + (precoMax ? 1 : 0) + (dia ? 1 : 0);
  const hoje = diaIso(0);
  const amanha = diaIso(1);

  function clearFilters() {
    setCategory("");
    setRating(0);
    setDia("");
    setPrecoMax(0);
    setQuery("");
    setLocation("");
    setBairros([]);
  }

  return (
    <div className="zoop-discovery zoop-stagger">
      <header className="zoop-discovery__intro zoop-reveal">
        <DiscoveryTitle />
        <form onSubmit={(event) => event.preventDefault()} role="search">
          <label><Search /><AutocompleteInput value={query} onValueChange={setQuery} onPick={pickSearch} placeholder="Nome, serviço ou especialidade" aria-label="Buscar por nome, serviço ou especialidade" /></label>
          <label><MapPin /><AutocompleteInput kind="location" value={location} onValueChange={setLocation} onPick={() => undefined} placeholder="Cidade ou bairro" aria-label="Cidade ou bairro" /></label>
          <button className="zoop-primary-button" type="submit">Buscar</button>
        </form>
      </header>

      <div className="zoop-category-row zoop-reveal">
        <button className={!category ? "is-active" : ""} type="button" onClick={() => setCategory("")}><SlidersHorizontal />Todos os serviços</button>
        {serviceCategories.map(({ slug, label, icon: Icon }) => (
          <button className={category === slug ? "is-active" : ""} type="button" onClick={() => setCategory(category === slug ? "" : slug)} key={slug}><Icon />{label}</button>
        ))}
      </div>

      <div className="zoop-discovery-layout">
        <aside className={`zoop-panel zoop-discovery-filters zoop-reveal ${filtrosAbertos ? "is-open" : ""}`}>
          <button className="zoop-panel__heading zoop-filtros-toggle" type="button" aria-expanded={filtrosAbertos} onClick={() => setFiltrosAbertos((aberto) => !aberto)}>
            <h2>Filtros{filtrosAtivos > 0 && <b className="zoop-nav-badge">{filtrosAtivos}</b>}</h2><SlidersHorizontal />
          </button>
          <fieldset><legend>Tipo de serviço</legend>{serviceCategories.map(({ slug, label }) => <label key={slug}><input type="checkbox" checked={category === slug} onChange={() => setCategory(category === slug ? "" : slug)} />{label}</label>)}</fieldset>
          {availableBairros.length > 0 && (
            <fieldset>
              <legend>Bairro</legend>
              {availableBairros.map((bairro) => (
                <label key={bairro}>
                  <input type="checkbox" checked={bairros.includes(bairro)} onChange={() => setBairros((current) => current.includes(bairro) ? current.filter((item) => item !== bairro) : [...current, bairro])} />
                  {bairro}
                </label>
              ))}
            </fieldset>
          )}
          <fieldset><legend>Avaliação</legend>{[3, 4, 4.5].map((value) => <button className={rating === value ? "is-active" : ""} type="button" onClick={() => setRating(rating === value ? 0 : value)} key={value}><Star fill="currentColor" /> {String(value).replace(".", ",")} ou mais</button>)}</fieldset>
          <fieldset><legend>Preço</legend>{PRECOS_MAXIMOS.map((value) => <button className={precoMax === value ? "is-active" : ""} type="button" onClick={() => setPrecoMax(precoMax === value ? 0 : value)} key={value}>Até {formatPreco(value)}</button>)}</fieldset>
          <fieldset className="zoop-filtro-dia">
            <legend>Atende no dia</legend>
            <button className={dia === hoje ? "is-active" : ""} type="button" onClick={() => setDia(dia === hoje ? "" : hoje)}>Hoje</button>
            <button className={dia === amanha ? "is-active" : ""} type="button" onClick={() => setDia(dia === amanha ? "" : amanha)}>Amanhã</button>
            <input type="date" aria-label="Escolher outro dia" min={hoje} value={dia} onChange={(event) => setDia(event.target.value)} />
            {nearby && dia && <small>Em &quot;perto de mim&quot; este filtro não vale; clique em &quot;Ver todos&quot;.</small>}
          </fieldset>
          <button className="zoop-text-button" type="button" onClick={clearFilters}>Limpar filtros</button>
        </aside>

        <section className="zoop-discovery-results zoop-reveal">
          <div className={`zoop-panel zoop-nearby-banner ${nearby ? "is-active" : ""}`}>
            <span className="zoop-nearby-banner__icon"><LocateFixed /></span>
            <div>
              <strong>{nearby ? `Mostrando profissionais em até ${RAIO_KM} km de você` : "Quer ver quem está mais perto?"}</strong>
              <small>{geoError || (nearby ? (nearby.some((item) => item.tempoCarroMin != null) ? "Ordenados pelo tempo de carro, com o trânsito de agora." : "Resultados ordenados pela distância.") : "Usamos sua localização apenas para esta busca.")}</small>
            </div>
            {nearby ? (
              <button className="zoop-secondary-button" type="button" onClick={stopNearby}><X /> Ver todos</button>
            ) : (
              <button className="zoop-primary-button" type="button" onClick={locateMe} disabled={locating}><MapPin /> {locating ? "Localizando..." : "Perto de mim"}</button>
            )}
          </div>

          <div className="zoop-results-heading">
            <h2>{loading ? "Carregando profissionais..." : `${total} ${total === 1 ? "resultado encontrado" : "resultados encontrados"}`}</h2>
            <select className="zoop-select" value={sort} onChange={(event) => setSort(event.target.value as Sort)} aria-label="Ordenar resultados">
              <option value="relevancia">Mais relevantes</option>
              <option value="avaliacao">Melhor avaliados</option>
              <option value="preco">Menor preço</option>
              <option value="nome">Nome (A–Z)</option>
              {nearby && <option value="distancia">Mais próximos</option>}
            </select>
          </div>

          {loading && <div className="zoop-panel"><LoadingState label="Carregando profissionais..." /></div>}
          {error && !loading && <div className="zoop-panel"><ErrorState message="Não foi possível carregar os profissionais." onRetry={() => setReload((value) => value + 1)} /></div>}
          {!loading && !error && visible.length === 0 && (
            <div className="zoop-panel">
              <EmptyState
                title="Nenhum profissional encontrado"
                description="Tente outro termo de busca ou limpe os filtros."
                action={<button className="zoop-secondary-button" type="button" onClick={clearFilters}>Limpar filtros</button>}
              />
            </div>
          )}
          {!loading && visible.map((item, index) => {
            const specialties = splitServicos(item.servicos);
            return (
              <article className="zoop-panel zoop-result-card" key={item.id}>
                <PersonAvatar initials={initialsOf(item.nomePrestador)} name={item.nomePrestador} tone={tones[index % tones.length]} size="lg" photoUrl={item.fotoUrl} />
                <div className="zoop-result-card__main">
                  <h3>{item.nomePrestador}</h3>
                  <p>{formatPrestadorType(item.type)}</p>
                  <span><Star fill="currentColor" /> {formatRating(item.avaliacaoMedia)} <b>•</b> <MapPin /> {placeOf(item)}</span>
                  <small className="zoop-preco">{item.precoMinimo != null ? `A partir de ${formatPreco(item.precoMinimo)}` : "Preços a combinar"}</small>
                  {item.distanciaKm != null && (
                    <small className="zoop-distance">
                      {item.tempoCarroMin != null
                        ? `${duracao(item.tempoCarroMin)} de carro agora · ${km(item.distanciaKm)}`
                        : `${km(item.distanciaKm)} de você`}
                    </small>
                  )}
                </div>
                <div className="zoop-specialty-list">{specialties.slice(0, 4).map((specialty) => <span key={specialty}>{specialty}</span>)}</div>
                <div className="zoop-result-card__schedule"><small>Horário de atendimento</small><strong>{item.horarioFuncionamento || "Não informado"}</strong></div>
                <div className="zoop-result-card__price"><small>Avaliação</small><strong>{formatRating(item.avaliacaoMedia)}</strong><Link className="zoop-primary-button" href={`/profissionais/${item.id}`}>Ver perfil</Link></div>
              </article>
            );
          })}
          {!loading && !error && totalPages > 1 && (
            <nav className="zoop-pagination" aria-label="Páginas de resultados">
              <button className="zoop-secondary-button" type="button" onClick={() => goToPage(pageIndex - 1)} disabled={pageIndex === 0}>Anterior</button>
              <span>Página {pageIndex + 1} de {totalPages}</span>
              <button className="zoop-secondary-button" type="button" onClick={() => goToPage(pageIndex + 1)} disabled={pageIndex + 1 >= totalPages}>Próxima</button>
            </nav>
          )}
        </section>
      </div>
    </div>
  );
}

const noop = () => () => {};

/** false no servidor e na hidratação; true depois que a página está ativa no navegador. */
function useIsClient() {
  return useSyncExternalStore(noop, () => true, () => false);
}

/** yyyy-MM-dd de hoje mais `dias`, no fuso do navegador. */
function diaIso(dias: number) {
  const data = new Date();
  data.setDate(data.getDate() + dias);
  return `${data.getFullYear()}-${String(data.getMonth() + 1).padStart(2, "0")}-${String(data.getDate()).padStart(2, "0")}`;
}

export default function ServicesPage() {
  // Sem isso, o visitante que abria o link direto (ou dava F5) ficava preso em "Carregando...".
  const isClient = useIsClient();
  return (
    <PublicShell>
      {isClient ? (
        <Suspense fallback={<ServicesFallback />}>
          <ServicesContent />
        </Suspense>
      ) : (
        <ServicesFallback />
      )}
    </PublicShell>
  );
}
