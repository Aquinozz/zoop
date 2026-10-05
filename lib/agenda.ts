/** Duração de um atendimento, em minutos. Igual à regra de conflito do backend. */
export const SLOT_MINUTES = 30;

const pad = (value: number) => String(value).padStart(2, "0");

/** Extrai a primeira faixa "HH:mm - HH:mm" do horário informado pelo prestador; usa 08h–18h se não houver. */
export function workingRange(horario?: string | null) {
  const match = horario?.match(/(\d{1,2})[:h](\d{2})?\s*(?:-|–|às|a|até)\s*(\d{1,2})[:h](\d{2})?/i);
  if (!match) return { start: 8 * 60, end: 18 * 60 };
  const start = Number(match[1]) * 60 + Number(match[2] ?? 0);
  const end = Number(match[3]) * 60 + Number(match[4] ?? 0);
  return end > start ? { start, end } : { start: 8 * 60, end: 18 * 60 };
}

/** Horários (HH:mm) oferecidos no dia: dentro do expediente e pelo menos 30 minutos à frente de `now`. */
export function slotsFor(day: Date, horario?: string | null, now: Date = new Date()) {
  const { start, end } = workingRange(horario);
  const slots: string[] = [];
  for (let minutes = start; minutes + SLOT_MINUTES <= end; minutes += SLOT_MINUTES) {
    const slot = new Date(day);
    slot.setHours(Math.floor(minutes / 60), minutes % 60, 0, 0);
    if (slot.getTime() > now.getTime() + 30 * 60 * 1000) {
      slots.push(`${pad(slot.getHours())}:${pad(slot.getMinutes())}`);
    }
  }
  return slots;
}

const toMinutes = (time: string) => {
  const [hours, minutes] = time.split(":").map(Number);
  return hours * 60 + minutes;
};

/** Um horário está ocupado se já existe agendamento começando a menos de um atendimento de distância (mesma regra do backend). */
export function isTaken(slot: string, busy: string[]) {
  return busy.some((time) => Math.abs(toMinutes(time) - toMinutes(slot)) < SLOT_MINUTES);
}

/** Data local no formato yyyy-MM-dd (sem conversão de fuso). */
export const isoDay = (date: Date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
