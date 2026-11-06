import type { DiaSemana, HorarioDia, HorarioServico } from "./types";

/** O que a agenda precisa saber do profissional: a semana estruturada, as datas bloqueadas e o texto antigo. */
export type AgendaDoProfissional = {
  horarioFuncionamento?: string | null;
  horarios?: HorarioDia[] | null;
  horariosPorServico?: HorarioServico[] | null;
  diasBloqueados?: string[] | null;
};

/**
 * Agenda de um serviço: a semana dele, se o profissional deu um horário próprio (ex.: banho e tosa só de manhã); senão,
 * a semana de atendimento. Sem serviço escolhido, a semana de atendimento. Mesma regra do backend.
 */
export function agendaDoServico<T extends AgendaDoProfissional>(agenda: T | null | undefined, servico?: string | null): T | null | undefined {
  const nome = servico?.trim().toLowerCase();
  if (!agenda || !nome) return agenda;
  const proprios = (agenda.horariosPorServico ?? []).filter((horario) => horario.servico.trim().toLowerCase() === nome);
  return proprios.length ? { ...agenda, horarios: proprios.map(({ dia, abre, fecha }) => ({ dia, abre, fecha })) } : agenda;
}

/** Na ordem de `Date.getDay()`. */
const DIAS: DiaSemana[] = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];

/** Passo da grade e duração de sempre de um atendimento, em minutos. Igual ao backend. */
export const SLOT_MINUTES = 30;

/** Durações que o tutor escolhe num serviço cobrado por hora: de 30 minutos a 8 horas, de meia em meia hora. */
export const DURACOES = Array.from({ length: 16 }, (_, index) => (index + 1) * SLOT_MINUTES);

const pad = (value: number) => String(value).padStart(2, "0");

/** Extrai a primeira faixa "HH:mm - HH:mm" do horário informado pelo prestador; usa 08h–18h se não houver. */
export function workingRange(horario?: string | null) {
  const match = horario?.match(/(\d{1,2})[:h](\d{2})?\s*(?:-|–|às|a|até)\s*(\d{1,2})[:h](\d{2})?/i);
  if (!match) return { start: 8 * 60, end: 18 * 60 };
  const start = Number(match[1]) * 60 + Number(match[2] ?? 0);
  const end = Number(match[3]) * 60 + Number(match[4] ?? 0);
  return end > start ? { start, end } : { start: 8 * 60, end: 18 * 60 };
}

/**
 * Períodos de atendimento do dia, em minutos; vazio se o profissional não atende (dia fora da semana ou data bloqueada).
 * Um dia pode ter dois períodos (intervalo de almoço). Sem semana estruturada, vale o texto do horário para todos os dias.
 */
export function rangesFor(day: Date, agenda?: AgendaDoProfissional | string | null) {
  if (!agenda || typeof agenda === "string") return [workingRange(agenda)];
  if (agenda.diasBloqueados?.includes(isoDay(day))) return [];
  if (!agenda.horarios?.length) return [workingRange(agenda.horarioFuncionamento)];
  return agenda.horarios
    .filter((item) => item.dia === DIAS[day.getDay()])
    .map((item) => ({ start: toMinutes(item.abre), end: toMinutes(item.fecha) }))
    .sort((a, b) => a.start - b.start);
}

export const diaDisponivel = (day: Date, agenda?: AgendaDoProfissional | string | null) => rangesFor(day, agenda).length > 0;

/**
 * Horários (HH:mm) oferecidos no dia: pelo menos 30 minutos à frente de `now` e com o atendimento inteiro (`duracao`)
 * dentro do expediente.
 */
export function slotsFor(day: Date, agenda?: AgendaDoProfissional | string | null, now: Date = new Date(), duracao = SLOT_MINUTES) {
  const slots: string[] = [];
  for (const { start, end } of rangesFor(day, agenda)) {
    for (let minutes = start; minutes + duracao <= end; minutes += SLOT_MINUTES) {
      const slot = new Date(day);
      slot.setHours(Math.floor(minutes / 60), minutes % 60, 0, 0);
      if (slot.getTime() > now.getTime() + 30 * 60 * 1000) {
        slots.push(`${pad(slot.getHours())}:${pad(slot.getMinutes())}`);
      }
    }
  }
  return slots;
}

function toMinutes(time: string) {
  const [hours, minutes] = time.split(":").map(Number);
  return hours * 60 + minutes;
}

/**
 * Um horário está ocupado se o atendimento (`duracao` minutos a partir dele) cruza algum bloco ocupado. O backend manda
 * os blocos de 30 minutos de cada agendamento: um das 10h às 11h vem como 10:00 e 10:30.
 */
export function isTaken(slot: string, busy: string[], duracao = SLOT_MINUTES) {
  const inicio = toMinutes(slot);
  return busy.some((time) => toMinutes(time) > inicio - SLOT_MINUTES && toMinutes(time) < inicio + duracao);
}

/** O bloco `hora` está dentro do atendimento que começa em `inicio` e dura `duracao` minutos? */
export function cobre(inicio: string, duracao: number, hora: string) {
  return toMinutes(hora) >= toMinutes(inicio) && toMinutes(hora) < toMinutes(inicio) + duracao;
}

/** Data local no formato yyyy-MM-dd (sem conversão de fuso). */
export function isoDay(date: Date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}
