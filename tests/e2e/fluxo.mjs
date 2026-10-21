// Teste de ponta a ponta do fluxo principal, pela interface:
//   tutor agenda → horário fica bloqueado → profissional confirma (e não consegue finalizar antes do horário)
//   → finaliza o atendimento de demonstração de ontem → tutor avalia → avaliação aparece no perfil público.
//
// Pré-requisitos: backend e frontend rodando com os dados de demonstração (DataInitializer).
// Uso: npm run test:e2e            (BASE_URL padrão: http://localhost:5173)
//
// O teste CRIA dados (agendamento e avaliação). Por isso só roda contra localhost,
// a menos que E2E_ALLOW_REMOTE=1 seja definido de propósito.
import assert from "node:assert/strict";

import { openBrowser, sleep } from "./browser.mjs";

const BASE = (process.env.BASE_URL ?? "http://localhost:5173").replace(/\/$/, "");
if (!/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(BASE) && process.env.E2E_ALLOW_REMOTE !== "1") {
  console.error(`BASE_URL (${BASE}) não é localhost. Este teste grava dados; defina E2E_ALLOW_REMOTE=1 se for mesmo intencional.`);
  process.exit(2);
}

const PROFISSIONAL_EMAIL = "clinica@petfeliz.com";
const comentario = `Atendimento excelente (e2e ${Date.now()})`;
const page = await openBrowser();
const passo = (texto) => console.log(`• ${texto}`);

async function entrarComo(conta, destino) {
  await page.goto(`${BASE}/entrar`);
  await page.evaluate("localStorage.clear()");
  await page.goto(`${BASE}/entrar`);
  await page.click(".zoop-test-accounts button", conta);
  await page.click(".zoop-login-submit");
  await page.waitFor(`location.pathname === ${JSON.stringify(destino)}`, `painel ${destino} após login`);
  await sleep(1200);
}

try {
  passo("Tutor entra pela conta de demonstração");
  await entrarComo("Tutor", "/tutor");

  const prestadores = await page.evaluate(`fetch('/api/prestadores/busca?q=Pet%20Feliz&size=20').then((r) => r.json())`);
  const profissional = prestadores.itens.find((item) => item.email === PROFISSIONAL_EMAIL);
  assert.ok(profissional, "profissional de demonstração não encontrado");

  passo("Tutor escolhe dia e horário no perfil do profissional");
  await page.goto(`${BASE}/profissionais/${profissional.id}`);
  await page.click('.zoop-booking-calendar [aria-label="Próximo mês"]');
  // Um dia do mês seguinte em que o profissional atende (a agenda dele fecha alguns dias da semana).
  // A partir do dia 10 para o número ter dois dígitos e não casar com outro dia na busca por texto.
  const dia = await page.evaluate(`[...document.querySelectorAll(".zoop-booking-calendar > div:last-child button")].find((el) => !el.disabled && Number(el.innerText) >= 10)?.innerText.trim()`);
  assert.ok(dia, "nenhum dia disponível no mês seguinte");
  await page.click(".zoop-booking-calendar > div:last-child button", dia);
  await page.waitFor("document.querySelector('.zoop-time-grid button:not(:disabled)')", "horários livres do dia");
  await sleep(800);
  const horario = await page.text(".zoop-time-grid button:not(:disabled)");
  await page.click(".zoop-time-grid button:not(:disabled)");
  await page.click(".zoop-booking-card > .zoop-primary-button", "Solicitar agendamento");
  await page.waitFor("document.querySelector('.zoop-success-modal')", "confirmação do agendamento");
  assert.match(await page.text(".zoop-success-modal"), /Solicitação enviada/);
  console.log(`  agendado para o dia ${dia} às ${horario}`);

  passo("O mesmo horário passa a aparecer como ocupado");
  await page.goto(`${BASE}/profissionais/${profissional.id}`);
  await page.click('.zoop-booking-calendar [aria-label="Próximo mês"]');
  await page.click(".zoop-booking-calendar > div:last-child button", dia);
  await page.waitFor(`[...document.querySelectorAll('.zoop-time-grid button')].some((el) => el.innerText.trim() === ${JSON.stringify(horario)} && el.disabled)`, `horário ${horario} bloqueado`);

  passo("Profissional confirma o atendimento na agenda");
  await entrarComo("Profissional", "/profissional");
  await page.goto(`${BASE}/profissional/agenda`);
  for (let semana = 0; semana < 10; semana++) {
    await sleep(1200);
    if (await page.evaluate("!!document.querySelector('.zoop-agenda-event[data-status=AGENDADO]')")) break;
    await page.click('[aria-label="Próxima semana"]');
  }
  await page.click(".zoop-agenda-event[data-status=AGENDADO]");
  await page.click(".zoop-split-actions button", "Confirmar");
  await page.click(".zoop-modal-actions .zoop-primary-button", "Confirmar");
  await page.waitFor("document.querySelector('.zoop-appointment-detail .zoop-status')?.innerText.includes('Confirmado')", "status Confirmado");
  // O atendimento recém-marcado ainda não aconteceu, então "Finalizar" fica desabilitado até o horário.
  assert.ok(await page.evaluate(`[...document.querySelectorAll(".zoop-split-actions button")].find((el) => el.innerText.includes("Finalizar"))?.disabled`), "Finalizar deveria estar desabilitado antes do horário");

  passo("Profissional finaliza o atendimento de demonstração que já aconteceu (ontem)");
  // Os dados de demonstração sempre têm um atendimento confirmado no passado (DataInitializer).
  const finalizavel = `[...document.querySelectorAll(".zoop-split-actions button")].find((el) => el.innerText.includes("Finalizar") && !el.disabled)`;
  // Ontem está na semana atual, ou na anterior quando hoje é segunda-feira.
  await page.click(".zoop-page button", "Hoje").catch(() => undefined);
  let achou = false;
  for (let semana = 0; semana < 2 && !achou; semana++) {
    await sleep(1500);
    const eventos = await page.evaluate("document.querySelectorAll('.zoop-agenda-event[data-status=CONFIRMADO]').length");
    for (let i = 0; i < eventos && !achou; i++) {
      await page.evaluate(`document.querySelectorAll('.zoop-agenda-event[data-status=CONFIRMADO]')[${i}].click()`);
      await sleep(400);
      achou = await page.evaluate(`!!(${finalizavel})`);
    }
    if (!achou) await page.click('[aria-label="Semana anterior"]');
  }
  assert.ok(achou, "nenhum atendimento passado para finalizar: reinicie o backend para recriar o de demonstração");
  await page.evaluate(`${finalizavel}.click()`);
  await page.click(".zoop-modal-actions .zoop-primary-button", "Finalizar");
  await page.waitFor("document.querySelector('.zoop-appointment-detail .zoop-status')?.innerText.includes('Concluído')", "status Concluído");

  passo("Tutor avalia o atendimento no histórico");
  await entrarComo("Tutor", "/tutor");
  await page.goto(`${BASE}/tutor/historico`);
  await page.click(".zoop-history-record__body > button", "Avaliar");
  await page.click(".zoop-history-record__details .zoop-primary-button", "Avaliar atendimento");
  await page.waitFor("document.querySelectorAll('.zoop-rating-input button').length === 5", "estrelas do formulário");
  await page.evaluate("document.querySelectorAll('.zoop-rating-input button')[4].click()");
  await page.type(".zoop-modal textarea", comentario);
  await page.click(".zoop-modal-actions .zoop-primary-button", "Publicar avaliação");
  await page.waitFor("[...document.querySelectorAll('.zoop-history-record .zoop-status')].some((el) => el.innerText.includes('5/5'))", "nota 5/5 no histórico");

  passo("A avaliação aparece no perfil público do profissional");
  await page.goto(`${BASE}/profissionais/${profissional.id}`);
  await page.waitFor(`document.querySelector('.zoop-public-reviews')?.innerText.includes(${JSON.stringify(comentario)})`, "comentário no perfil público");

  console.log("\n✔ Fluxo completo: agendar → bloquear horário → confirmar → finalizar (só depois do horário) → avaliar → publicar");
} catch (error) {
  await page.screenshot("e2e-falha.png").catch(() => undefined);
  console.error(`\n✖ ${error.message}\n  (tela salva em e2e-falha.png)`);
  process.exitCode = 1;
} finally {
  await page.close();
}
