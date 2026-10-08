import assert from "node:assert/strict";
import test from "node:test";

const zoopTitle =
  /<title[^>]*>\s*Zoop\s*—\s*Conectando quem ama, com quem cuida\s*<\/title>/i;

test("renders the Zoop home page HTML", async () => {
  const workerUrl = new URL("../dist/server/index.js", import.meta.url);
  workerUrl.searchParams.set("test", `${process.pid}-${Date.now()}`);
  const { default: worker } = await import(workerUrl.href);

  const response = await worker.fetch(
    new Request("http://localhost/", {
      headers: { accept: "text/html" },
    }),
    {
      ASSETS: {
        fetch: async () => new Response("Not found", { status: 404 }),
      },
    },
    {
      waitUntil() {},
      passThroughOnException() {},
    },
  );

  assert.equal(response.status, 200);
  assert.match(
    response.headers.get("content-type") ?? "",
    /^text\/html\b/i,
  );
  assert.match(await response.text(), zoopTitle);
});

async function render(path) {
  const workerUrl = new URL("../dist/server/index.js", import.meta.url);
  workerUrl.searchParams.set("test", `${process.pid}-${Date.now()}-${path}`);
  const { default: worker } = await import(workerUrl.href);
  return worker.fetch(
    new Request(`http://localhost${path}`, { headers: { accept: "text/html" } }),
    { ASSETS: { fetch: async () => new Response("Not found", { status: 404 }) } },
    { waitUntil() {}, passThroughOnException() {} },
  );
}

test("renderiza as páginas públicas no servidor", async () => {
  const paginas = [
    ["/entrar", /Entrar na Zoop/],
    ["/cadastro", /Criar conta na Zoop/],
    ["/servicos", /Encontre o cuidado/],
  ];
  for (const [path, conteudo] of paginas) {
    const response = await render(path);
    assert.equal(response.status, 200, path);
    assert.match(await response.text(), conteudo, path);
  }
});

test("painéis logados respondem sem expor conteúdo antes do login", async () => {
  for (const path of ["/tutor", "/profissional/agenda", "/comunidade", "/mensagens", "/admin"]) {
    const response = await render(path);
    assert.equal(response.status, 200, path);
    const html = await response.text();
    assert.match(html, /Carregando/, path);
    assert.doesNotMatch(html, /Solicitações pendentes|Meus pets<\/h1>/, path);
  }
});
