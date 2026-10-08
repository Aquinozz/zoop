"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Bell } from "lucide-react";

import { formatDateTime } from "@/lib/format";
import { notificacaoService } from "@/lib/services";
import type { Notificacao } from "@/lib/types";

const INTERVALO = 30000;

/** Sino do cabeçalho: mostra quantos avisos não foram lidos e, ao abrir, a lista (que então é marcada como lida). */
export function Notificacoes() {
  const pathname = usePathname();
  const [naoLidas, setNaoLidas] = useState(0);
  const [aberto, setAberto] = useState(false);
  const [lista, setLista] = useState<Notificacao[] | null>(null);

  // Consulta leve a cada 30 s e a cada troca de página, só com a aba visível.
  useEffect(() => {
    let cancelado = false;
    const consultar = () => {
      if (document.hidden) return;
      notificacaoService.naoLidas().then((total) => { if (!cancelado) setNaoLidas(total); }).catch(() => undefined);
    };
    consultar();
    const timer = window.setInterval(consultar, INTERVALO);
    return () => {
      cancelado = true;
      window.clearInterval(timer);
    };
  }, [pathname]);

  function alternar() {
    if (aberto) {
      setAberto(false);
      return;
    }
    setAberto(true);
    setLista(null);
    notificacaoService.listar()
      .then((dados) => {
        setLista(dados);
        setNaoLidas(0);
        if (dados.some((item) => !item.lida)) notificacaoService.marcarLidas().catch(() => undefined);
      })
      .catch(() => setLista([]));
  }

  return (
    <div className="zoop-notificacoes">
      <button type="button" className="zoop-notificacoes__sino" aria-haspopup="dialog" aria-expanded={aberto} aria-label={naoLidas ? `Notificações: ${naoLidas} não lidas` : "Notificações"} onClick={alternar}>
        <Bell />
        {naoLidas > 0 && <b className="zoop-nav-badge">{naoLidas > 99 ? "99+" : naoLidas}</b>}
      </button>
      {aberto && (
        <>
          <button className="zoop-account-menu-backdrop" type="button" aria-label="Fechar notificações" onClick={() => setAberto(false)} />
          <div className="zoop-notificacoes__painel" role="dialog" aria-label="Notificações">
            <h2>Notificações</h2>
            {lista === null ? (
              <p>Carregando...</p>
            ) : lista.length === 0 ? (
              <p>Nenhuma notificação por enquanto.</p>
            ) : (
              <ul>
                {lista.map((item) => (
                  <li className={item.lida ? "" : "is-nova"} key={item.id}>
                    <Link href={item.link} onClick={() => setAberto(false)}>
                      <span>{item.texto}</span>
                      <small>{formatDateTime(item.criadaEm)}</small>
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </>
      )}
    </div>
  );
}
