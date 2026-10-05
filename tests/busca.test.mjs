import assert from "node:assert/strict";
import test from "node:test";

import { load, mockApi } from "./support/load.mjs";

const prestador = (id, nome, type, bairro, servicos) => ({ id, nomePrestador: nome, email: `${id}@email.com`, type, bairro, cidade: "Salvador", servicos });
const pagina = (itens) => ({ itens, pagina: 0, tamanho: itens.length, total: itens.length, totalPaginas: 1 });

const requests = await mockApi(({ url }) => {
  if (url.startsWith("/prestadores/busca")) {
    return pagina([
      prestador(3, "Clínica Pet Feliz", "CLINICA_VETERINARIA", "Cajazeiras", "Consulta, Vacinação, Banho e Tosa"),
      prestador(6, "Dr. Carlos Mendes", "VETERINARIO", "Rio Vermelho", "Consulta, Vacinação"),
    ]);
  }
  if (url.startsWith("/prestadores/locais")) {
    return [{ bairro: "Pituba", cidade: "Salvador" }, { bairro: "Graça", cidade: "Salvador" }];
  }
  return null;
});

const { prestadorService } = await load("/lib/services.ts");
const search = await load("/lib/search-index.ts");

test("buscar monta a query só com os filtros preenchidos", async () => {
  requests.length = 0;
  await prestadorService.buscar({ q: "banho", tipos: ["BANHO_E_TOSA", "PETSHOP"], bairros: ["Pituba"], notaMin: 4, ordem: "nome", page: 2, size: 10, local: "" });
  const params = new URLSearchParams(requests[0].url.split("?")[1]);
  assert.equal(params.get("q"), "banho");
  assert.equal(params.get("tipos"), "BANHO_E_TOSA,PETSHOP");
  assert.equal(params.get("bairros"), "Pituba");
  assert.equal(params.get("notaMin"), "4");
  assert.equal(params.get("ordem"), "nome");
  assert.equal(params.get("page"), "2");
  assert.equal(params.get("size"), "10");
  assert.equal(params.has("local"), false);
});

test("autocomplete não consulta o servidor com menos de 3 caracteres", async () => {
  requests.length = 0;
  assert.deepEqual(await search.fetchSuggestions("ve", "search"), []);
  assert.equal(requests.length, 0);
});

test("autocomplete de busca junta categoria, profissionais e serviços sem repetir", async () => {
  requests.length = 0;
  const sugestoes = await search.fetchSuggestions("Vac", "search");
  assert.equal(requests.length, 1);
  assert.match(requests[0].url, /\/prestadores\/busca\?.*q=Vac/);
  const profissionais = sugestoes.filter((item) => item.type === "prestador");
  assert.deepEqual(profissionais.map((item) => item.href), ["/profissionais/3", "/profissionais/6"]);
  const servicos = sugestoes.filter((item) => item.type === "servico").map((item) => item.label);
  assert.deepEqual(servicos, ["Vacinação"]);
});

test("autocomplete sugere a categoria e não repete o serviço com o mesmo nome", async () => {
  const sugestoes = await search.fetchSuggestions("banho", "search");
  assert.equal(sugestoes[0].type, "categoria");
  assert.equal(sugestoes[0].label, "Banho e Tosa");
  assert.equal(sugestoes[0].href, "/servicos?categoria=banho-e-tosa");
  assert.equal(sugestoes.some((item) => item.type === "servico" && item.label === "Banho e Tosa"), false);
});

test("autocomplete de local ignora acentos e lista bairro e cidade", async () => {
  const bairros = await search.fetchSuggestions("graca", "location");
  assert.deepEqual(bairros.map((item) => item.label), ["Graça"]);
  const cidades = await search.fetchSuggestions("salv", "location");
  assert.deepEqual(cidades.map((item) => `${item.label}|${item.detail}`), ["Salvador|Cidade"]);
});
