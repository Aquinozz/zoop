"use client";

import { useEffect, useState, type ReactNode } from "react";
import Link from "next/link";

import { PublicHeader } from "@/components/zoop/public-header";
import { authService } from "@/lib/services";

/** Moldura das páginas de termos, privacidade e LGPD: cabeçalho público, título, data e texto corrido. */
export function DocumentoLegal({ titulo, atualizadoEm, children }: { titulo: string; atualizadoEm: string; children: ReactNode }) {
  return (
    <div className="site-shell">
      <PublicHeader />
      <main className="page-width zoop-legal">
        <h1>{titulo}</h1>
        <p className="zoop-legal__data">Última atualização: {atualizadoEm}</p>
        {children}
        <p className="zoop-legal__rodape">
          Veja também os <Link href="/termos">termos de uso</Link>, a <Link href="/privacidade">política de privacidade</Link> e os{" "}
          <Link href="/lgpd">seus direitos pela LGPD</Link>.
        </p>
      </main>
    </div>
  );
}

/** E-mail de atendimento configurado no servidor (o mesmo do "Esqueceu a senha?"). */
export function EmailDeContato() {
  const [email, setEmail] = useState("");
  useEffect(() => {
    authService.contato().then(setEmail).catch(() => undefined);
  }, []);
  return email ? <a href={`mailto:${email}`}>{email}</a> : <>o e-mail de contato mostrado na tela de login</>;
}
