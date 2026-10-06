import { isoDay } from "./agenda";
import type { Periodo } from "./types";

export type AtalhoPeriodo = "mes" | "30dias" | "3meses" | "ano";

export const atalhosPeriodo: { id: AtalhoPeriodo; label: string }[] = [
  { id: "mes", label: "Este mês" },
  { id: "30dias", label: "Últimos 30 dias" },
  { id: "3meses", label: "Últimos 3 meses" },
  { id: "ano", label: "Este ano" },
];

/** Período (datas locais, inclusive) de cada atalho, a partir de `hoje`. */
export function periodoDoAtalho(atalho: AtalhoPeriodo, hoje: Date = new Date()): Periodo {
  const ano = hoje.getFullYear();
  const mes = hoje.getMonth();
  switch (atalho) {
    case "mes":
      return { de: isoDay(new Date(ano, mes, 1)), ate: isoDay(new Date(ano, mes + 1, 0)) };
    case "30dias":
      return { de: isoDay(new Date(ano, mes, hoje.getDate() - 29)), ate: isoDay(hoje) };
    case "3meses":
      return { de: isoDay(new Date(ano, mes - 2, 1)), ate: isoDay(new Date(ano, mes + 1, 0)) };
    case "ano":
      return { de: isoDay(new Date(ano, 0, 1)), ate: isoDay(new Date(ano, 11, 31)) };
  }
}

/** Mesmo limite do backend: de <= ate e no máximo 366 dias. Devolve a mensagem de erro ou null. */
export function validarPeriodo({ de, ate }: Periodo): string | null {
  if (!de || !ate) return "Informe as duas datas do período.";
  const inicio = new Date(`${de}T00:00:00`);
  const fim = new Date(`${ate}T00:00:00`);
  if (Number.isNaN(inicio.getTime()) || Number.isNaN(fim.getTime())) return "Informe datas válidas.";
  if (inicio > fim) return "A data inicial deve ser anterior ou igual à final.";
  const dias = Math.round((fim.getTime() - inicio.getTime()) / 86400000) + 1;
  return dias > 366 ? "O período deve ter no máximo 366 dias." : null;
}

/** "01/10/2026 a 31/10/2026" */
export function formatarPeriodo({ de, ate }: Periodo): string {
  const br = (iso: string) => iso.split("-").reverse().join("/");
  return `${br(de)} a ${br(ate)}`;
}
