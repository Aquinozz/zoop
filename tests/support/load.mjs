// Carrega módulos TypeScript do projeto (com o alias "@/") para os testes de unidade.
import { after } from "node:test";
import { fileURLToPath } from "node:url";

import { createServer } from "vite";

const root = fileURLToPath(new URL("../..", import.meta.url));

const vite = await createServer({
  appType: "custom",
  configFile: false,
  root,
  logLevel: "silent",
  resolve: { alias: { "@": root } },
  server: { middlewareMode: true },
});

after(async () => {
  await vite.close();
});

/** @param {string} path caminho a partir da raiz, ex.: "/lib/format.ts" */
export function load(path) {
  return vite.ssrLoadModule(path);
}

/**
 * Troca o transporte do axios por uma função local e devolve a lista de requisições feitas.
 * @param {(request: { method: string, url: string }) => unknown} respond
 */
export async function mockApi(respond) {
  const { api } = await load("/lib/api.ts");
  const requests = [];
  api.defaults.adapter = async (config) => {
    const request = { method: (config.method ?? "get").toUpperCase(), url: config.url ?? "", data: config.data };
    requests.push(request);
    return { data: respond(request), status: 200, statusText: "OK", headers: {}, config };
  };
  return requests;
}
