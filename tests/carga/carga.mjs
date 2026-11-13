// Teste de carga da API: visitantes buscando profissionais, tutores e profissionais logados abrindo as telas.
// Só leituras (GET), com a mistura de chamadas que as telas fazem. Faz 2 logins no começo e nada mais grava.
//
// Pré-requisitos: backend rodando com os dados de demonstração (DataInitializer), num banco descartável.
// Uso: npm run test:carga
//   USUARIOS=10,50,100   usuários simultâneos; vários valores rodam um depois do outro (padrão 10,50,100)
//   DURACAO=30           segundos em cada nível (padrão 30)
//   P95_MS=500           falha se o p95 geral de algum nível passar disso (padrão 500)
//   BASE_URL             padrão http://localhost:8080 (backend direto; pelo nginx, use .../api)
//   VISITANTES=1         só as leituras públicas, sem login (pico de visitas, link compartilhado)
//
// Só roda contra localhost, a menos que CARGA_ALLOW_REMOTE=1: o site publicado usa o banco de produção.
const BASE = (process.env.BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");
if (!/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?(\/api)?$/.test(BASE) && process.env.CARGA_ALLOW_REMOTE !== "1") {
  console.error(`BASE_URL (${BASE}) não é localhost. Carga no site publicado bate no banco de produção; defina CARGA_ALLOW_REMOTE=1 se for mesmo intencional.`);
  process.exit(2);
}

const NIVEIS = (process.env.USUARIOS ?? "10,50,100").split(",").map(Number);
const DURACAO_MS = Number(process.env.DURACAO ?? 30) * 1000;
const P95_MS = Number(process.env.P95_MS ?? 500);

async function login(email) {
  const resposta = await fetch(`${BASE}/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, senha: "123456" }),
  });
  if (!resposta.ok) throw new Error(`Login de ${email} falhou: ${resposta.status}`);
  return (await resposta.json()).token;
}

const tutor = await login("bianca@email.com");
const profissional = await login("clinica@petfeliz.com");
const ids = (await (await fetch(`${BASE}/prestadores`)).json()).map((p) => p.id);
const hoje = new Date().toISOString().slice(0, 10);
const qualquer = (lista) => lista[Math.floor(Math.random() * lista.length)];

/** [peso, nome no relatório, caminho, token]: o peso é a fração aproximada do tráfego. */
const chamadas = [
  [20, "busca", () => `/prestadores/busca?${qualquer(["", "q=banho", "tipos=VETERINARIO", "ordem=avaliacao", "notaMin=4", "precoMax=100"])}`],
  [15, "perfil", () => `/prestadores/${qualquer(ids)}`],
  [10, "avaliacoes", () => `/prestadores/${qualquer(ids)}/avaliacoes?page=0&size=5`],
  [10, "horarios", () => `/prestadores/${qualquer(ids)}/horarios-ocupados?data=${hoje}`],
  [5, "top", () => "/prestadores/top-avaliados?limit=3"],
  [10, "tutor:agenda", () => "/appointment", tutor],
  [5, "tutor:pets", () => "/pets", tutor],
  [8, "tutor:notificacoes", () => "/notificacoes", tutor],
  [3, "tutor:favoritos", () => "/favoritos", tutor],
  [10, "prof:agenda", () => "/appointment", profissional],
  [4, "prof:avaliacoes", () => "/reviews", profissional],
];
if (process.env.VISITANTES === "1") chamadas.splice(0, chamadas.length, ...chamadas.filter(([, , , token]) => !token));
const pesoTotal = chamadas.reduce((soma, [peso]) => soma + peso, 0);
function sortear() {
  let sorteio = Math.random() * pesoTotal;
  return chamadas.find(([peso]) => (sorteio -= peso) < 0) ?? chamadas[0];
}

const percentil = (ordenados, p) => ordenados[Math.min(ordenados.length - 1, Math.floor((p / 100) * ordenados.length))] ?? 0;

async function rodar(usuarios) {
  const medidas = new Map(); // nome → { tempos: [], erros, status }
  const fim = Date.now() + DURACAO_MS;
  async function usuario() {
    while (Date.now() < fim) {
      const [, nome, caminho, token] = sortear();
      const inicio = performance.now();
      let status = 0;
      try {
        const resposta = await fetch(`${BASE}${caminho()}`, { headers: token ? { Authorization: `Bearer ${token}` } : {} });
        await resposta.arrayBuffer();
        status = resposta.status;
      } catch {
        status = "rede";
      }
      const medida = medidas.get(nome) ?? { tempos: [], erros: 0, status: {} };
      medida.tempos.push(performance.now() - inicio);
      if (status !== 200) {
        medida.erros++;
        medida.status[status] = (medida.status[status] ?? 0) + 1;
      }
      medidas.set(nome, medida);
    }
  }
  await Promise.all(Array.from({ length: usuarios }, usuario));

  const linhas = [...medidas].map(([nome, { tempos, erros, status }]) => {
    tempos.sort((a, b) => a - b);
    return {
      chamada: nome, total: tempos.length, erros: erros ? `${erros} ${JSON.stringify(status)}` : 0,
      p50: Math.round(percentil(tempos, 50)), p95: Math.round(percentil(tempos, 95)), p99: Math.round(percentil(tempos, 99)), max: Math.round(tempos.at(-1)),
    };
  }).sort((a, b) => b.p95 - a.p95);
  const todos = [...medidas.values()].flatMap((m) => m.tempos).sort((a, b) => a - b);
  const erros = [...medidas.values()].reduce((soma, m) => soma + m.erros, 0);
  const geral = { usuarios, req_s: Math.round(todos.length / (DURACAO_MS / 1000)), total: todos.length, erros_pct: +((erros / todos.length) * 100).toFixed(2), p50: Math.round(percentil(todos, 50)), p95: Math.round(percentil(todos, 95)), p99: Math.round(percentil(todos, 99)) };
  console.log(`\n=== ${usuarios} usuários simultâneos, ${DURACAO_MS / 1000}s (tempos em ms) ===`);
  console.table(linhas);
  console.table([geral]);
  return geral;
}

const resultados = [];
for (const usuarios of NIVEIS) resultados.push(await rodar(usuarios));

const reprovados = resultados.filter((r) => r.erros_pct > 1 || r.p95 > P95_MS);
for (const r of reprovados) console.error(`✗ ${r.usuarios} usuários: ${r.erros_pct}% de erros, p95 ${r.p95} ms (limites: 1% e ${P95_MS} ms)`);
process.exit(reprovados.length ? 1 : 0);
