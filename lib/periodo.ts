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

/** Períodos do resumo no painel do profissional. */
export type PeriodoResumo = "hoje" | "semana" | "quinzena" | "mes";

export const periodosResumo: { id: PeriodoResumo; label: string }[] = [
  { id: "hoje", label: "Hoje" },
  { id: "semana", label: "Semana" },
  { id: "quinzena", label: "Quinzena" },
  { id: "mes", label: "Mês" },
];

/** Semana de segunda a domingo (como a agenda); quinzena do dia 1 ao 15 ou do 16 ao fim do mês. */
export function periodoDoResumo(periodo: PeriodoResumo, hoje: Date = new Date()): Periodo {
  const ano = hoje.getFullYear();
  const mes = hoje.getMonth();
  const dia = hoje.getDate();
  switch (periodo) {
    case "hoje":
      return { de: isoDay(hoje), ate: isoDay(hoje) };
    case "semana": {
      const segunda = dia - ((hoje.getDay() + 6) % 7);
      return { de: isoDay(new Date(ano, mes, segunda)), ate: isoDay(new Date(ano, mes, segunda + 6)) };
    }
    case "quinzena":
      return dia <= 15
        ? { de: isoDay(new Date(ano, mes, 1)), ate: isoDay(new Date(ano, mes, 15)) }
        : { de: isoDay(new Date(ano, mes, 16)), ate: isoDay(new Date(ano, mes + 1, 0)) };
    case "mes":
      return { de: isoDay(new Date(ano, mes, 1)), ate: isoDay(new Date(ano, mes + 1, 0)) };
  }
}

/** "21 de outubro", "19 a 25 de outubro" ou "26 de outubro a 1 de novembro". */
export function descreverPeriodo({ de, ate }: Periodo): string {
  const data = (iso: string) => {
    const [a, m, d] = iso.split("-").map(Number);
    return new Date(a, m - 1, d);
  };
  const inicio = data(de);
  const fim = data(ate);
  const mes = (date: Date) => date.toLocaleDateString("pt-BR", { month: "long" });
  if (de === ate) return `${inicio.getDate()} de ${mes(inicio)}`;
  if (inicio.getMonth() === fim.getMonth() && inicio.getFullYear() === fim.getFullYear()) {
    return `${inicio.getDate()} a ${fim.getDate()} de ${mes(fim)}`;
  }
  return `${inicio.getDate()} de ${mes(inicio)} a ${fim.getDate()} de ${mes(fim)}`;
}
