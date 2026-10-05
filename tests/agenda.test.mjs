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

test("isoDay formata a data local sem trocar o dia por causa do fuso", () => {
  assert.equal(agenda.isoDay(new Date(2026, 0, 3, 23, 59)), "2026-01-03");
  assert.equal(agenda.isoDay(new Date(2026, 11, 31, 0, 0)), "2026-12-31");
});
