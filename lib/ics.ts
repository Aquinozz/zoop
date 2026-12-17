/** Baixa um arquivo .ics (Google Agenda, Apple, Outlook) com o atendimento. Gerado no navegador, sem servidor. */
export function baixarNaAgenda(evento: { id: number; titulo: string; inicio: Date; minutos: number; local?: string; descricao?: string }) {
  const utc = (data: Date) => data.toISOString().replace(/[-:]/g, "").replace(/\.\d{3}/, "");
  // Vírgula, ponto e vírgula, barra e quebra de linha precisam de escape no formato iCalendar (RFC 5545).
  const texto = (valor: string) => valor.replace(/[\;,]/g, (c) => `\\${c}`).replace(/\r?\n/g, "\\n");
  const fim = new Date(evento.inicio.getTime() + evento.minutos * 60_000);
  const linhas = [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//Zoop//Agendamentos//PT-BR",
    "BEGIN:VEVENT",
    `UID:agendamento-${evento.id}@zoop`,
    `DTSTAMP:${utc(new Date())}`,
    `DTSTART:${utc(evento.inicio)}`,
    `DTEND:${utc(fim)}`,
    `SUMMARY:${texto(evento.titulo)}`,
    evento.local ? `LOCATION:${texto(evento.local)}` : "",
    evento.descricao ? `DESCRIPTION:${texto(evento.descricao)}` : "",
    "END:VEVENT",
    "END:VCALENDAR",
  ].filter(Boolean);
  const url = URL.createObjectURL(new Blob([linhas.join("\r\n")], { type: "text/calendar;charset=utf-8" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = `zoop-agendamento-${evento.id}.ics`;
  link.click();
  URL.revokeObjectURL(url);
}
