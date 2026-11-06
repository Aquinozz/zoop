import assert from "node:assert/strict";
import test from "node:test";

import { load } from "./support/load.mjs";

const format = await load("/lib/format.ts");

test("toBackendDateTime gera dd/MM/yyyy HH:mm:ss no horário local", () => {
  assert.equal(format.toBackendDateTime(new Date(2026, 9, 5, 14, 30)), "05/10/2026 14:30:00");
  assert.equal(format.toBackendDateTime(new Date(2027, 0, 1, 8, 0)), "01/01/2027 08:00:00");
});

test("a data enviada volta igual quando o backend responde em ISO local", () => {
  const original = new Date(2026, 11, 24, 9, 30);
  const parsed = format.parseBackendDate("2026-12-24T09:30:00");
  assert.equal(parsed.getTime(), original.getTime());
});

test("statusLabel e statusTone cobrem os quatro status e toleram valores desconhecidos", () => {
  assert.equal(format.statusLabel("AGENDADO"), "Aguardando confirmação");
  assert.equal(format.statusLabel("CONFIRMADO"), "Confirmado");
  assert.equal(format.statusLabel("FINALIZADO"), "Concluído");
  assert.equal(format.statusLabel("CANCELADO"), "Cancelado");
  assert.equal(format.statusTone("AGENDADO"), "warning");
  assert.equal(format.statusTone("CONFIRMADO"), "info");
  assert.equal(format.statusTone("FINALIZADO"), "success");
  assert.equal(format.statusTone("CANCELADO"), "danger");
  assert.equal(format.statusLabel("OUTRO"), "OUTRO");
  assert.equal(format.statusTone("OUTRO"), "neutral");
});

test("tomDoAgendamento fica amarelo enquanto um novo horário proposto espera resposta", () => {
  assert.equal(format.tomDoAgendamento({ status: "CONFIRMADO" }), "info");
  assert.equal(format.tomDoAgendamento({ status: "CONFIRMADO", dataHoraProposta: "2026-10-28T15:00:00" }), "warning");
  assert.equal(format.tomDoAgendamento({ status: "FINALIZADO", dataHoraProposta: "2026-10-28T15:00:00" }), "success");
  assert.equal(format.temPropostaAberta({ status: "CANCELADO", dataHoraProposta: "2026-10-28T15:00:00" }), false);
});

test("anos usa singular e plural", () => {
  assert.equal(format.anos(1), "1 ano");
  assert.equal(format.anos(0), "0 anos");
  assert.equal(format.anos(7), "7 anos");
});

test("formatRating mostra 'Novo' sem nota e vírgula decimal com nota", () => {
  assert.equal(format.formatRating(undefined), "Novo");
  assert.equal(format.formatRating(0), "Novo");
  assert.equal(format.formatRating(4.5), "4,5");
  assert.equal(format.formatRating(5), "5,0");
});

test("splitServicos separa por vírgula e ignora vazios", () => {
  assert.deepEqual(format.splitServicos("Consulta, Vacinação ,, Banho"), ["Consulta", "Vacinação", "Banho"]);
  assert.deepEqual(format.splitServicos(null), []);
});

test("initialsOf ignora títulos e limita a duas letras", () => {
  assert.equal(format.initialsOf("Dr. Carlos Mendes"), "CM");
  assert.equal(format.initialsOf("Clínica Pet Feliz"), "CP");
  assert.equal(format.initialsOf("Bianca"), "B");
  assert.equal(format.initialsOf(""), "?");
});

test("formatPrestadorType traduz os tipos do backend", () => {
  assert.equal(format.formatPrestadorType("CRECHE_PET"), "Hospedagem");
  assert.equal(format.formatPrestadorType("BANHO_E_TOSA"), "Banho e Tosa");
  assert.equal(format.formatPrestadorType(undefined), "Profissional");
});

test("errorMessage usa a mensagem da API ou o texto padrão", () => {
  assert.equal(format.errorMessage({ response: { data: { message: "Horário ocupado" } } }, "padrão"), "Horário ocupado");
  assert.equal(format.errorMessage(new Error("rede"), "padrão"), "padrão");
});

test("formatPreco escreve em reais ou A combinar, e precoDoServico acha o serviço sem diferenciar maiúsculas", () => {
  assert.equal(format.formatPreco(60).replace(/\s/g, " "), "R$ 60,00");
  assert.equal(format.formatPreco(1250.5).replace(/\s/g, " "), "R$ 1.250,50");
  assert.equal(format.formatPreco(undefined), "A combinar");
  assert.equal(format.formatPreco(null), "A combinar");
  const precos = [{ servico: "Banho e Tosa", preco: 60 }, { servico: "Passeio", preco: 40, porHora: true }];
  assert.equal(format.precoDoServico(precos, " banho e tosa ").replace(/\s/g, " "), "R$ 60,00");
  assert.equal(format.precoDoServico(precos, "Passeio").replace(/\s/g, " "), "R$ 40,00/h");
  assert.equal(format.precoDoServico(precos, "Consulta"), "A combinar");
});

test("formatDuracao e servicoEDuracao mostram a duração só quando passa dos 30 minutos", () => {
  assert.equal(format.formatDuracao(30), "30 min");
  assert.equal(format.formatDuracao(60), "1h");
  assert.equal(format.formatDuracao(90), "1h30");
  assert.equal(format.servicoEDuracao({ servico: "Passeio", duracaoMinutos: 120 }), "Passeio · 2h");
  assert.equal(format.servicoEDuracao({ servico: "Consulta", duracaoMinutos: 30 }), "Consulta");
  assert.equal(format.servicoEDuracao({}), "Atendimento");
});
