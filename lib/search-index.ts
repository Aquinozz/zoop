import { serviceCategories } from "./categories";
import { formatPrestadorType, splitServicos } from "./format";
import { prestadorService } from "./services";
import type { PrestadorResponseDto } from "./types";

export const MIN_AUTOCOMPLETE_CHARS = 3;
const CACHE_MS = 5 * 60 * 1000;
const MAX_SUGGESTIONS = 8;

export type SuggestionKind = "search" | "location";

export type Suggestion =
  | { type: "prestador"; id: number; label: string; detail: string; href: string }
  | { type: "categoria"; label: string; detail: string; href: string }
  | { type: "servico"; label: string; detail: string; href: string }
  | { type: "local"; label: string; detail: string; href: string };

let cache: { at: number; data: Promise<PrestadorResponseDto[]> } | null = null;

/** Lista pública de prestadores, compartilhada entre todos os campos de busca e renovada a cada 5 min. */
export function loadPrestadores(): Promise<PrestadorResponseDto[]> {
  if (!cache || Date.now() - cache.at > CACHE_MS) {
    const data = prestadorService.listar().catch((error) => {
      cache = null;
      throw error;
    });
    cache = { at: Date.now(), data };
  }
  return cache.data;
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

/** Casa pelo rótulo; se `extra` for passado, também casa por ele com prioridade menor (ex.: tipo do profissional). */
function sortByRank<T extends { label: string }>(items: T[], term: string, extra?: (item: T) => string) {
  return items
    .map((item) => {
      const byLabel = rank(item.label, term);
      const byExtra = extra && byLabel < 0 && rank(extra(item), term) >= 0 ? 3 : -1;
      return { item, score: byLabel >= 0 ? byLabel : byExtra };
    })
    .filter(({ score }) => score >= 0)
    .sort((a, b) => a.score - b.score || a.item.label.localeCompare(b.item.label, "pt-BR"))
    .map(({ item }) => item);
}

export function buildSuggestions(prestadores: PrestadorResponseDto[], rawTerm: string, kind: SuggestionKind): Suggestion[] {
  const term = normalize(rawTerm);
  if (term.length < MIN_AUTOCOMPLETE_CHARS) return [];

  if (kind === "location") {
    const places = new Map<string, Suggestion>();
    prestadores.forEach((item) => {
      const cidade = item.cidade?.trim();
      const bairro = item.bairro?.trim();
      if (bairro) {
        const key = `b:${normalize(bairro)}`;
        if (!places.has(key)) places.set(key, { type: "local", label: bairro, detail: cidade ? `Bairro · ${cidade}` : "Bairro", href: `/servicos?local=${encodeURIComponent(bairro)}` });
      }
      if (cidade) {
        const key = `c:${normalize(cidade)}`;
        if (!places.has(key)) places.set(key, { type: "local", label: cidade, detail: "Cidade", href: `/servicos?local=${encodeURIComponent(cidade)}` });
      }
    });
    return sortByRank(Array.from(places.values()), term).slice(0, MAX_SUGGESTIONS);
  }

  const categorias: Suggestion[] = serviceCategories.map((category) => ({
    type: "categoria",
    label: category.label,
    detail: "Categoria",
    href: `/servicos?categoria=${category.slug}`,
  }));

  const categoryLabels = new Set(serviceCategories.map((category) => normalize(category.label)));
  const servicos = new Map<string, Suggestion>();
  prestadores.forEach((item) => {
    splitServicos(item.servicos).forEach((servico) => {
      const key = normalize(servico);
      if (!servicos.has(key) && !categoryLabels.has(key)) servicos.set(key, { type: "servico", label: servico, detail: "Serviço", href: `/servicos?q=${encodeURIComponent(servico)}` });
    });
  });

  const profissionais: Suggestion[] = prestadores.map((item) => ({
    type: "prestador",
    id: item.id,
    label: item.nomePrestador,
    detail: [formatPrestadorType(item.type), item.bairro].filter(Boolean).join(" · "),
    href: `/profissionais/${item.id}`,
  }));

  // Categorias primeiro (poucas e mais genéricas), depois profissionais e serviços.
  return [
    ...sortByRank(categorias, term).slice(0, 2),
    ...sortByRank(profissionais, term, (item) => item.detail).slice(0, 4),
    ...sortByRank(Array.from(servicos.values()), term),
  ].slice(0, MAX_SUGGESTIONS);
}
