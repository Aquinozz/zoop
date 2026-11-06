import assert from "node:assert/strict";
import test from "node:test";

import { load } from "./support/load.mjs";

const agenda = await load("/lib/agenda.ts");

test("workingRange entende os formatos de horário usados pelos prestadores", () => {
  assert.deepEqual(agenda.workingRange("08:00 - 18:00"), { start: 480, end: 1080 });
  assert.deepEqual(agenda.workingRange("Seg a Sex: 08h às 18h | Sáb: 08h às 13h"), { start: 480, end: 1080 });
  assert.deepEqual(agenda.workingRange("Seg a Sex, 09:30 - 17:00"), { start: 570, end: 1020 });
});

test("workingRange usa 08h–18h quando não há horário ou ele é inválido", () => {
  const padrao = { start: 480, end: 1080 };
  assert.deepEqual(agenda.workingRange(undefined), padrao);
  assert.deepEqual(agenda.workingRange("Sob consulta"), padrao);
  assert.deepEqual(agenda.workingRange("18:00 - 08:00"), padrao);
});

test("slotsFor oferece horários de 30 em 30 minutos dentro do expediente", () => {
  const agora = new Date(2026, 9, 5, 12, 0);
  const amanha = new Date(2026, 9, 6);
  const slots = agenda.slotsFor(amanha, "09:00 - 11:00", agora);
  assert.deepEqual(slots, ["09:00", "09:30", "10:00", "10:30"]);
});

test("slotsFor não oferece horários passados nem a menos de 30 minutos de agora", () => {
  const agora = new Date(2026, 9, 5, 10, 10);
  const hoje = new Date(2026, 9, 5);
  const slots = agenda.slotsFor(hoje, "09:00 - 12:00", agora);
  assert.deepEqual(slots, ["11:00", "11:30"]);
});

test("isTaken bloqueia o próprio horário e os que se sobrepõem, como o backend", () => {
  assert.equal(agenda.isTaken("10:00", ["10:00"]), true);
  assert.equal(agenda.isTaken("10:00", ["10:15"]), true);
  assert.equal(agenda.isTaken("10:30", ["10:15"]), true);
  assert.equal(agenda.isTaken("10:30", ["10:00"]), false);
  assert.equal(agenda.isTaken("09:30", ["10:00"]), false);
  assert.equal(agenda.isTaken("10:00", []), false);
});

test("com duração escolhida, o atendimento inteiro precisa caber e estar livre", () => {
  const agora = new Date(2026, 9, 11, 8, 0);
  const amanha = new Date(2026, 9, 12);
  assert.deepEqual(agenda.slotsFor(amanha, "09:00 - 11:00", agora, 90), ["09:00", "09:30"]);
  // Atendimento das 10h às 11h chega como os blocos 10:00 e 10:30.
  assert.equal(agenda.isTaken("09:00", ["10:00", "10:30"], 60), false);
  assert.equal(agenda.isTaken("09:00", ["10:00", "10:30"], 90), true);
  assert.equal(agenda.isTaken("11:00", ["10:00", "10:30"], 60), false);
  assert.equal(agenda.cobre("10:00", 60, "10:30"), true);
  assert.equal(agenda.cobre("10:00", 60, "11:00"), false);
});

test("isoDay formata a data local sem trocar o dia por causa do fuso", () => {
  assert.equal(agenda.isoDay(new Date(2026, 0, 3, 23, 59)), "2026-01-03");
  assert.equal(agenda.isoDay(new Date(2026, 11, 31, 0, 0)), "2026-12-31");
});

// Semana estruturada: segunda a sexta 09h–12h, sábado 08h–10h, com o dia 13/10/2026 bloqueado.
const semana = {
  horarioFuncionamento: "Seg a Sex: 09h às 12h | Sáb: 08h às 10h",
  horarios: [
    ...["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"].map((dia) => ({ dia, abre: "09:00", fecha: "12:00" })),
    { dia: "SATURDAY", abre: "08:00", fecha: "10:00" },
  ],
  diasBloqueados: ["2026-10-13"],
};
const muitoAntes = new Date(2026, 9, 1, 8, 0);

test("slotsFor usa o período do dia da semana quando há agenda estruturada", () => {
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 12), semana, muitoAntes), ["09:00", "09:30", "10:00", "10:30", "11:00", "11:30"]); // segunda
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 17), semana, muitoAntes), ["08:00", "08:30", "09:00", "09:30"]); // sábado
});

test("dia sem atendimento ou bloqueado não oferece horários", () => {
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 18), semana, muitoAntes), []); // domingo
  assert.equal(agenda.diaDisponivel(new Date(2026, 9, 18), semana), false);
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 13), semana, muitoAntes), []); // terça bloqueada
  assert.equal(agenda.diaDisponivel(new Date(2026, 9, 13), semana), false);
  assert.equal(agenda.diaDisponivel(new Date(2026, 9, 14), semana), true);
});

test("sem agenda estruturada vale o texto do horário em todos os dias; data bloqueada continua valendo", () => {
  const soTexto = { horarioFuncionamento: "09:00 - 11:00", horarios: [], diasBloqueados: ["2026-10-13"] };
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 18), soTexto, muitoAntes), ["09:00", "09:30", "10:00", "10:30"]); // domingo
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 13), soTexto, muitoAntes), []);
});

test("dois períodos no mesmo dia pulam o intervalo de almoço", () => {
  const comAlmoco = { horarios: [{ dia: "MONDAY", abre: "14:00", fecha: "15:30" }, { dia: "MONDAY", abre: "09:00", fecha: "10:30" }], diasBloqueados: [] };
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 12), comAlmoco, muitoAntes), ["09:00", "09:30", "10:00", "14:00", "14:30", "15:00"]);
  assert.equal(agenda.diaDisponivel(new Date(2026, 9, 12), comAlmoco), true);
  assert.equal(agenda.diaDisponivel(new Date(2026, 9, 13), comAlmoco), false);
});

test("serviço com horário próprio usa os dias e horários dele; os outros seguem a semana", () => {
  const clinica = {
    horarios: [{ dia: "MONDAY", abre: "08:00", fecha: "10:00" }, { dia: "TUESDAY", abre: "08:00", fecha: "10:00" }],
    horariosPorServico: [{ servico: "Banho e Tosa", dia: "TUESDAY", abre: "09:00", fecha: "10:00" }],
    diasBloqueados: [],
  };
  const banho = agenda.agendaDoServico(clinica, " banho e tosa ");
  assert.equal(agenda.diaDisponivel(new Date(2026, 9, 12), banho), false); // segunda: o banho não acontece
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 13), banho, muitoAntes), ["09:00", "09:30"]); // terça
  // Sem horário próprio, ou sem serviço escolhido, vale a semana de atendimento.
  assert.equal(agenda.agendaDoServico(clinica, "Consulta"), clinica);
  assert.equal(agenda.agendaDoServico(clinica, ""), clinica);
  assert.deepEqual(agenda.slotsFor(new Date(2026, 9, 12), agenda.agendaDoServico(clinica, "Consulta"), muitoAntes), ["08:00", "08:30", "09:00", "09:30"]);
});
