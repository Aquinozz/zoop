import assert from "node:assert/strict";
import test from "node:test";

import { load, mockApi } from "./support/load.mjs";

const periodo = await load("/lib/periodo.ts");

test("atalhos de período calculam as datas a partir de hoje", () => {
  const hoje = new Date(2026, 9, 5); // 05/10/2026
  assert.deepEqual(periodo.periodoDoAtalho("mes", hoje), { de: "2026-10-01", ate: "2026-10-31" });
  assert.deepEqual(periodo.periodoDoAtalho("30dias", hoje), { de: "2026-09-06", ate: "2026-10-05" });
  assert.deepEqual(periodo.periodoDoAtalho("3meses", hoje), { de: "2026-08-01", ate: "2026-10-31" });
  assert.deepEqual(periodo.periodoDoAtalho("ano", hoje), { de: "2026-01-01", ate: "2026-12-31" });
});

test("atalhos lidam com virada de ano e fevereiro", () => {
  assert.deepEqual(periodo.periodoDoAtalho("3meses", new Date(2026, 0, 15)), { de: "2025-11-01", ate: "2026-01-31" });
  assert.deepEqual(periodo.periodoDoAtalho("mes", new Date(2028, 1, 10)), { de: "2028-02-01", ate: "2028-02-29" });
});

test("validarPeriodo segue o limite do backend", () => {
  assert.equal(periodo.validarPeriodo({ de: "2026-10-01", ate: "2026-10-31" }), null);
  assert.equal(periodo.validarPeriodo({ de: "2025-10-06", ate: "2026-10-06" }), null); // 366 dias
  assert.match(periodo.validarPeriodo({ de: "2025-10-05", ate: "2026-10-06" }), /366 dias/);
  assert.match(periodo.validarPeriodo({ de: "2026-10-10", ate: "2026-10-01" }), /anterior ou igual/);
  assert.match(periodo.validarPeriodo({ de: "", ate: "2026-10-01" }), /duas datas/);
});

test("formatarPeriodo escreve as datas em formato brasileiro", () => {
  assert.equal(periodo.formatarPeriodo({ de: "2026-10-01", ate: "2026-10-31" }), "01/10/2026 a 31/10/2026");
});

test("períodos do resumo do painel: hoje, semana, quinzena e mês", () => {
  const quarta = new Date(2026, 9, 21); // 21/10/2026
  assert.deepEqual(periodo.periodoDoResumo("hoje", quarta), { de: "2026-10-21", ate: "2026-10-21" });
  assert.deepEqual(periodo.periodoDoResumo("semana", quarta), { de: "2026-10-19", ate: "2026-10-25" });
  assert.deepEqual(periodo.periodoDoResumo("quinzena", quarta), { de: "2026-10-16", ate: "2026-10-31" });
  assert.deepEqual(periodo.periodoDoResumo("mes", quarta), { de: "2026-10-01", ate: "2026-10-31" });
  // Domingo ainda é a semana que começou na segunda; semana pode virar o mês; primeira quinzena; fevereiro bissexto.
  assert.deepEqual(periodo.periodoDoResumo("semana", new Date(2026, 9, 25)), { de: "2026-10-19", ate: "2026-10-25" });
  assert.deepEqual(periodo.periodoDoResumo("semana", new Date(2026, 9, 30)), { de: "2026-10-26", ate: "2026-11-01" });
  assert.deepEqual(periodo.periodoDoResumo("quinzena", new Date(2026, 9, 15)), { de: "2026-10-01", ate: "2026-10-15" });
  assert.deepEqual(periodo.periodoDoResumo("quinzena", new Date(2028, 1, 20)), { de: "2028-02-16", ate: "2028-02-29" });
});

test("descreverPeriodo escreve o período por extenso", () => {
  assert.equal(periodo.descreverPeriodo({ de: "2026-10-21", ate: "2026-10-21" }), "21 de outubro");
  assert.equal(periodo.descreverPeriodo({ de: "2026-10-19", ate: "2026-10-25" }), "19 a 25 de outubro");
  assert.equal(periodo.descreverPeriodo({ de: "2026-10-26", ate: "2026-11-01" }), "26 de outubro a 1 de novembro");
});

test("relatorioService envia o período nas duas rotas", async () => {
  const requests = await mockApi(() => ({}));
  const { relatorioService } = await load("/lib/services.ts");
  await relatorioService.profissional({ de: "2026-10-01", ate: "2026-10-31" });
  await relatorioService.baixarCsv({ de: "2026-10-01", ate: "2026-10-31" });
  assert.equal(requests[0].url, "/relatorios/profissional?de=2026-10-01&ate=2026-10-31");
  assert.equal(requests[1].url, "/relatorios/profissional/atendimentos.csv?de=2026-10-01&ate=2026-10-31");
});
