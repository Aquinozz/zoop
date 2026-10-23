"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Bell, CalendarCheck, CalendarClock, CalendarX, CheckCheck, Trash2, X } from "lucide-react";

import { formatDateTime } from "@/lib/format";
import { notificacaoService } from "@/lib/services";
import type { Notificacao } from "@/lib/types";

const INTERVALO = 30000;

/**
 * Cor do aviso de atendimento, a mesma dos status: azul confirmação, amarelo pedido ou mudança de horário, verde
 * concluído, vermelho cancelamento. O servidor manda só o texto, então a cor sai das frases que ele usa.
 */
const AVISOS = [
  { tom: "danger", icone: CalendarX, frase: / cancelou / },
  { tom: "info", icone: CalendarCheck, frase: / confirmou | aceitou o novo horário/ },
  { tom: "success", icone: CheckCheck, frase: / concluiu / },
  { tom: "warning", icone: CalendarClock, frase: / pediu um agendamento | remarcou | propôs mudar / },
] as const;
/** Os outros avisos (avaliação, comunidade, conta) levam um sino neutro, para o texto de todos ficar alinhado. */
const AVISO_NEUTRO = { tom: "neutral", icone: Bell } as const;

/** Um aviso com link para o assunto e botão de apagar; usado no sino e em /notificacoes. */
export function ItemNotificacao({ item, onAbrir, onApagar }: { item: Notificacao; onAbrir?: () => void; onApagar: (item: Notificacao) => void }) {
  const aviso = AVISOS.find(({ frase }) => frase.test(item.texto)) ?? AVISO_NEUTRO;
  return (
    <li className={item.lida ? "" : "is-nova"}>
      <i className={`zoop-aviso-icone zoop-aviso-icone--${aviso.tom}`} aria-hidden="true"><aviso.icone /></i>
      <Link href={item.link} onClick={onAbrir}>
        <span>{item.texto}</span>
        <small>{formatDateTime(item.criadaEm)}</small>
      </Link>
      <button type="button" aria-label="Apagar notificação" title="Apagar" onClick={() => onApagar(item)}><X /></button>
    </li>
  );
}

/** "Apagar todas" pede um segundo clique para confirmar, sem abrir diálogo do navegador. */
export function ApagarTodas({ onConfirmar }: { onConfirmar: () => void }) {
  const [confirmando, setConfirmando] = useState(false);
  return confirmando ? (
    <span className="zoop-notificacoes__confirmar">
      <button className="zoop-text-button is-perigo" type="button" onClick={() => { setConfirmando(false); onConfirmar(); }}>Sim, apagar todas</button>
      <button className="zoop-text-button" type="button" onClick={() => setConfirmando(false)}>Cancelar</button>
    </span>
  ) : (
    <button className="zoop-text-button" type="button" onClick={() => setConfirmando(true)}><Trash2 /> Apagar todas</button>
  );
}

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

  function apagar(item: Notificacao) {
    setLista((atual) => atual?.filter((outro) => outro.id !== item.id) ?? null);
    notificacaoService.apagar(item.id).catch(() => undefined);
  }

  function apagarTodas() {
    setLista([]);
    notificacaoService.apagarTodas().catch(() => undefined);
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
              <ul className="zoop-notificacoes-lista">
                {lista.map((item) => <ItemNotificacao item={item} onAbrir={() => setAberto(false)} onApagar={apagar} key={item.id} />)}
              </ul>
            )}
            <footer>
              <Link className="zoop-text-button" href="/notificacoes" onClick={() => setAberto(false)}>Ver todas</Link>
              {!!lista?.length && <ApagarTodas onConfirmar={apagarTodas} />}
            </footer>
          </div>
        </>
      )}
    </div>
  );
}
