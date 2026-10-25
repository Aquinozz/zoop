import type { AppointmentStatus, TipoPrestador } from "./types";

export const prestadorTypeLabels: Record<TipoPrestador, string> = {
  CLINICA_VETERINARIA: "Clínica veterinária",
  VETERINARIO: "Médico-veterinário",
  PETSHOP: "Petshop",
  PASSEADOR: "Passeador",
  CRECHE_PET: "Hospedagem",
  BANHO_E_TOSA: "Banho e Tosa",
  PET_SITTER: "Cuidador de pets",
};

export function formatPrestadorType(type?: TipoPrestador | string | null): string {
  if (!type) return "Profissional";
  return prestadorTypeLabels[type as TipoPrestador] ?? type;
}

export function initialsOf(name?: string | null): string {
  return (name ?? "")
    .replace(/^(Dr\.|Dra\.)\s+/i, "")
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0])
    .join("")
    .toUpperCase() || "?";
}

export type StatusTone = "success" | "warning" | "info" | "neutral" | "gold" | "danger";

/** Mesmas cores no tutor e no prestador: amarelo aguardando, verde-escuro confirmado, verde concluído, vermelho cancelado. */
export const statusMeta: Record<AppointmentStatus, { label: string; tone: StatusTone }> = {
  AGENDADO: { label: "Aguardando confirmação", tone: "warning" },
  CONFIRMADO: { label: "Confirmado", tone: "info" },
  FINALIZADO: { label: "Concluído", tone: "success" },
  CANCELADO: { label: "Cancelado", tone: "danger" },
};

export function statusLabel(status: string): string {
  return statusMeta[status as AppointmentStatus]?.label ?? status;
}

export function statusTone(status: string): StatusTone {
  return statusMeta[status as AppointmentStatus]?.tone ?? "neutral";
}

/** Atendimento em aberto com novo horário proposto pelo profissional, esperando a resposta do tutor. */
export function temPropostaAberta(item: { status: string; dataHoraProposta?: string | null }): boolean {
  return (item.status === "AGENDADO" || item.status === "CONFIRMADO") && !!item.dataHoraProposta;
}

/** Cor da caixa do atendimento: a do status, mas amarela enquanto um novo horário proposto espera resposta. */
export function tomDoAgendamento(item: { status: string; dataHoraProposta?: string | null }): StatusTone {
  return temPropostaAberta(item) ? "warning" : statusTone(item.status);
}

const pad = (value: number) => String(value).padStart(2, "0");

/** Formato aceito pelo backend: dd/MM/yyyy HH:mm:ss */
export function toBackendDateTime(date: Date): string {
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}:00`;
}

/** O backend devolve LocalDateTime em ISO sem fuso (ex.: 2026-10-05T14:00:00), interpretado como horário local. */
export function parseBackendDate(value: string): Date {
  return new Date(value);
}

export function formatDateTime(value: string): string {
  const date = parseBackendDate(value);
  return `${date.toLocaleDateString("pt-BR", { day: "2-digit", month: "long" })}, ${formatTime(value)}`;
}

export function formatTime(value: string): string {
  return parseBackendDate(value).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
}

export function formatShortDate(value?: string | null): string {
  if (!value) return "—";
  return parseBackendDate(value).toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" });
}

export function anos(idade: number): string {
  return `${idade} ${idade === 1 ? "ano" : "anos"}`;
}

export function formatRating(value?: number | null): string {
  if (value == null || value <= 0) return "Novo";
  return value.toFixed(1).replace(".", ",");
}

const reais = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

/** "R$ 60,00"; sem preço, "A combinar". */
export function formatPreco(valor?: number | null): string {
  return valor == null ? "A combinar" : reais.format(valor);
}

/** Preço do serviço na lista do profissional (sem diferenciar maiúsculas e espaços). */
export function precoDoServico(precos: { servico: string; preco: number }[] | undefined, servico: string): number | undefined {
  const nome = servico.trim().toLowerCase();
  return precos?.find((item) => item.servico.trim().toLowerCase() === nome)?.preco;
}

export function splitServicos(servicos?: string | null): string[] {
  return (servicos ?? "")
    .split(",")
    .map((item) => item.trim())
    .filter(Boolean);
}

export function placeOf(item: { bairro?: string; cidade?: string }): string {
  return [item.bairro, item.cidade].filter(Boolean).join(" · ") || "Local não informado";
}

export function sameDay(a: Date, b: Date): boolean {
  return a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate();
}

export function capitalize(value: string): string {
  return value.charAt(0).toUpperCase() + value.slice(1);
}

export function errorMessage(err: unknown, fallback: string): string {
  return (err as { response?: { data?: { message?: string } } })?.response?.data?.message ?? fallback;
}
