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

test("relatorioService envia o período nas duas rotas", async () => {
  const requests = await mockApi(() => ({}));
  const { relatorioService } = await load("/lib/services.ts");
  await relatorioService.profissional({ de: "2026-10-01", ate: "2026-10-31" });
  await relatorioService.baixarCsv({ de: "2026-10-01", ate: "2026-10-31" });
  assert.equal(requests[0].url, "/relatorios/profissional?de=2026-10-01&ate=2026-10-31");
  assert.equal(requests[1].url, "/relatorios/profissional/atendimentos.csv?de=2026-10-01&ate=2026-10-31");
});
