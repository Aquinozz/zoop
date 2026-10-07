import { serviceCategories } from "./categories";
import { formatPrestadorType, splitServicos } from "./format";
import { prestadorService } from "./services";
import type { LocalDto } from "./types";

export const MIN_AUTOCOMPLETE_CHARS = 3;
const CACHE_MS = 5 * 60 * 1000;
const MAX_SUGGESTIONS = 8;
const MAX_PRESTADORES = 5;

export type SuggestionKind = "search" | "location";

export type Suggestion =
  | { type: "prestador"; id: number; label: string; detail: string; href: string }
  | { type: "categoria"; label: string; detail: string; href: string }
  | { type: "servico"; label: string; detail: string; href: string }
  | { type: "local"; label: string; detail: string; href: string; ponto?: { lat: number; lng: number } };

let locaisCache: { at: number; data: Promise<LocalDto[]> } | null = null;

/** Bairros/cidades com prestadores: lista pequena, compartilhada entre os campos e renovada a cada 5 min. */
export function loadLocais(): Promise<LocalDto[]> {
  if (!locaisCache || Date.now() - locaisCache.at > CACHE_MS) {
    const data = prestadorService.locais().catch((error) => {
      locaisCache = null;
      throw error;
    });
    locaisCache = { at: Date.now(), data };
  }
  return locaisCache.data;
}

export function normalize(value: string) {
  return value.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
}

/** 0 = começa com o termo, 1 = alguma palavra começa com o termo, 2 = contém o termo, -1 = não casa. */
function rank(text: string, term: string) {
  const value = normalize(text);
  if (value.startsWith(term)) return 0;
  if (value.split(/[\s,·-]+/).some((word) => word.startsWith(term))) return 1;
  return value.includes(term) ? 2 : -1;
}

function sortByRank<T extends { label: string }>(items: T[], term: string) {
  return items
    .map((item) => ({ item, score: rank(item.label, term) }))
    .filter(({ score }) => score >= 0)
    .sort((a, b) => a.score - b.score || a.item.label.localeCompare(b.item.label, "pt-BR"))
    .map(({ item }) => item);
}

async function locationSuggestions(term: string): Promise<Suggestion[]> {
  const locais = await loadLocais();
  const places = new Map<string, Suggestion>();
  locais.forEach(({ bairro, cidade }) => {
    if (bairro?.trim()) {
      const key = `b:${normalize(bairro)}`;
      if (!places.has(key)) places.set(key, { type: "local", label: bairro.trim(), detail: cidade ? `Bairro · ${cidade}` : "Bairro", href: `/servicos?local=${encodeURIComponent(bairro.trim())}` });
    }
    if (cidade?.trim()) {
      const key = `c:${normalize(cidade)}`;
      if (!places.has(key)) places.set(key, { type: "local", label: cidade.trim(), detail: "Cidade", href: `/servicos?local=${encodeURIComponent(cidade.trim())}` });
    }
  });
  return sortByRank(Array.from(places.values()), term).slice(0, MAX_SUGGESTIONS);
}

async function searchSuggestions(rawTerm: string, term: string): Promise<Suggestion[]> {
  const categorias: Suggestion[] = serviceCategories.map((category) => ({
    type: "categoria",
    label: category.label,
    detail: "Categoria",
    href: `/servicos?categoria=${category.slug}`,
  }));

  // O servidor filtra por nome, serviços, descrição e tipo; aqui chegam só os primeiros resultados.
  const { itens } = await prestadorService.buscar({ q: rawTerm.trim(), size: MAX_PRESTADORES });

  const profissionais: Suggestion[] = itens.map((item) => ({
    type: "prestador",
    id: item.id,
    label: item.nomePrestador,
    detail: [formatPrestadorType(item.type), item.bairro].filter(Boolean).join(" · "),
    href: `/profissionais/${item.id}`,
  }));

  const categoryLabels = new Set(serviceCategories.map((category) => normalize(category.label)));
  const servicos = new Map<string, Suggestion>();
  itens.forEach((item) => {
    splitServicos(item.servicos).forEach((servico) => {
      const key = normalize(servico);
      if (!servicos.has(key) && !categoryLabels.has(key)) servicos.set(key, { type: "servico", label: servico, detail: "Serviço", href: `/servicos?q=${encodeURIComponent(servico)}` });
    });
  });

  // Categorias primeiro (poucas e mais genéricas), depois profissionais e serviços.
  return [
    ...sortByRank(categorias, term).slice(0, 2),
    ...profissionais,
    ...sortByRank(Array.from(servicos.values()), term),
  ].slice(0, MAX_SUGGESTIONS);
}

/** Sugestões para o termo digitado (mínimo de 3 caracteres), consultando o servidor. */
export async function fetchSuggestions(rawTerm: string, kind: SuggestionKind): Promise<Suggestion[]> {
  const term = normalize(rawTerm);
  if (term.length < MIN_AUTOCOMPLETE_CHARS) return [];
  return kind === "location" ? locationSuggestions(term) : searchSuggestions(rawTerm, term);
}
