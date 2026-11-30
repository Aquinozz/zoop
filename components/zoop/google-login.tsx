"use client";

import { useEffect, useRef, useState } from "react";

import { authService } from "@/lib/services";

type Google = {
  accounts: {
    id: {
      initialize(opcoes: { client_id: string; callback: (resposta: { credential: string }) => void }): void;
      renderButton(elemento: HTMLElement, opcoes: Record<string, string | number>): void;
    };
  };
};

declare global {
  interface Window {
    google?: Google;
  }
}

let script: Promise<void> | null = null;
let clientId: Promise<string> | null = null;

function carregarScript() {
  script ??= new Promise<void>((pronto, falha) => {
    const tag = document.createElement("script");
    tag.src = "https://accounts.google.com/gsi/client";
    tag.async = true;
    tag.onload = () => pronto();
    tag.onerror = () => {
      script = null;
      falha(new Error("Não foi possível carregar o Google."));
    };
    document.head.appendChild(tag);
  });
  return script;
}

/**
 * Botão "Continuar com o Google" (Google Identity Services). Entrega o token (credential) para quem chamou, que o envia
 * ao backend. Não aparece quando o backend está sem GOOGLE_CLIENT_ID.
 */
export function BotaoGoogle({ onCredencial, texto = "continue_with", divisor }: {
  onCredencial: (credencial: string) => void;
  texto?: "signin_with" | "signup_with" | "continue_with";
  /** Onde fica o "ou" que separa o botão do formulário de e-mail e senha. */
  divisor?: "antes" | "depois";
}) {
  const alvo = useRef<HTMLDivElement>(null);
  const callback = useRef(onCredencial);
  const [pronto, setPronto] = useState(false);

  useEffect(() => {
    callback.current = onCredencial;
  }, [onCredencial]);

  useEffect(() => {
    let cancelado = false;
    clientId ??= authService.googleClientId().catch(() => "");
    clientId
      .then(async (id) => {
        if (!id || cancelado) return;
        await carregarScript();
        if (cancelado || !alvo.current || !window.google) return;
        window.google.accounts.id.initialize({ client_id: id, callback: (resposta) => callback.current(resposta.credential) });
        window.google.accounts.id.renderButton(alvo.current, {
          theme: "outline", size: "large", shape: "pill", text: texto, locale: "pt-BR", width: Math.min(alvo.current.clientWidth || 320, 400),
        });
        setPronto(true);
      })
      .catch(() => undefined);
    return () => {
      cancelado = true;
    };
  }, [texto]);

  const ou = pronto && divisor ? <div className="zoop-login-divider"><span>ou</span></div> : null;
  return (
    <>
      {divisor === "antes" && ou}
      <div ref={alvo} className="zoop-google-botao" />
      {divisor === "depois" && ou}
    </>
  );
}
