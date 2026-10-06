// Controle mínimo do Chrome/Chromium pelo DevTools Protocol, sem dependências.
import { spawn } from "node:child_process";
import { existsSync, writeFileSync } from "node:fs";

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

function chromeBinary() {
  const candidates = [process.env.CHROME_BIN, "/usr/bin/chromium", "/usr/bin/chromium-browser", "/usr/bin/google-chrome", "/usr/bin/google-chrome-stable"];
  const found = candidates.find((path) => path && existsSync(path));
  if (!found) throw new Error("Chrome/Chromium não encontrado. Defina CHROME_BIN com o caminho do navegador.");
  return found;
}

export async function openBrowser({ width = 1440, height = 1000, port = 9340 } = {}) {
  const chrome = spawn(chromeBinary(), ["--headless=new", "--disable-gpu", "--hide-scrollbars", `--remote-debugging-port=${port}`, `--window-size=${width},${height}`, "about:blank"], { stdio: "ignore" });

  let target;
  for (let attempt = 0; attempt < 60 && !target; attempt++) {
    try {
      const targets = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
      target = targets.find((item) => item.type === "page");
    } catch { /* o navegador ainda está subindo */ }
    if (!target) await sleep(200);
  }
  if (!target) throw new Error("Não foi possível conectar ao navegador.");

  const socket = new WebSocket(target.webSocketDebuggerUrl);
  await new Promise((resolve) => socket.addEventListener("open", resolve));
  let nextId = 0;
  const pending = new Map();
  socket.addEventListener("message", (event) => {
    const message = JSON.parse(event.data);
    if (message.id && pending.has(message.id)) {
      pending.get(message.id)(message);
      pending.delete(message.id);
    }
  });
  const send = (method, params = {}) => new Promise((resolve) => {
    const id = ++nextId;
    pending.set(id, resolve);
    socket.send(JSON.stringify({ id, method, params }));
  });
  await send("Page.enable");

  const page = {
    send,
    /** Avalia uma expressão JS na página e devolve o valor. */
    async evaluate(expression) {
      const response = await send("Runtime.evaluate", { expression, awaitPromise: true, returnByValue: true });
      if (response.result?.exceptionDetails) throw new Error(`Erro na página: ${response.result.exceptionDetails.exception?.description ?? expression}`);
      return response.result?.result?.value;
    },
    async goto(url, settle = 1500) {
      await send("Page.navigate", { url });
      await page.waitFor("document.readyState === 'complete'", `carregar ${url}`);
      await sleep(settle);
    },
    /** Espera a expressão ficar verdadeira; falha com a descrição se o tempo esgotar. */
    async waitFor(expression, description, timeout = 15000) {
      const start = Date.now();
      while (Date.now() - start < timeout) {
        try {
          if (await page.evaluate(`!!(${expression})`)) return;
        } catch { /* página em transição */ }
        await sleep(150);
      }
      throw new Error(`Tempo esgotado esperando: ${description}`);
    },
    /** Clica no primeiro elemento do seletor (opcionalmente filtrando pelo texto). */
    async click(selector, text = "") {
      const finder = `[...document.querySelectorAll(${JSON.stringify(selector)})].find((el) => !el.disabled && (!${JSON.stringify(text)} || el.innerText.includes(${JSON.stringify(text)})))`;
      await page.waitFor(finder, `elemento clicável ${selector}${text ? ` com "${text}"` : ""}`);
      await page.evaluate(`${finder}.click()`);
      await sleep(250);
    },
    async type(selector, text) {
      await page.waitFor(`document.querySelector(${JSON.stringify(selector)})`, `campo ${selector}`);
      await page.evaluate(`document.querySelector(${JSON.stringify(selector)}).focus()`);
      await send("Input.insertText", { text });
      await sleep(150);
    },
    text: (selector) => page.evaluate(`document.querySelector(${JSON.stringify(selector)})?.innerText ?? ""`),
    async screenshot(path) {
      const shot = await send("Page.captureScreenshot", { format: "png" });
      writeFileSync(path, Buffer.from(shot.result.data, "base64"));
    },
    async close() {
      socket.close();
      chrome.kill();
    },
  };
  return page;
}

export { sleep };
