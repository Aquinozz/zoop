"use client";

import { useEffect, useState } from "react";
import { Megaphone, Send } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { EmptyState, ErrorState, LoadingState, PageIntro } from "@/components/zoop/ui";
import { errorMessage, formatShortDate, formatTime } from "@/lib/format";
import { adminService } from "@/lib/services";
import type { ChatMensagem } from "@/lib/types";

const MAX_TEXTO = 2000;

/** A equipe escreve no grupo "Avisos Zoop", que todos os tutores e profissionais recebem em Mensagens. */
export default function AvisosPage() {
  const notice = useZoopNotice();
  const [avisos, setAvisos] = useState<ChatMensagem[] | null>(null);
  const [erro, setErro] = useState(false);
  const [versao, setVersao] = useState(0);
  const [texto, setTexto] = useState("");
  const [enviando, setEnviando] = useState(false);

  useEffect(() => {
    let cancelado = false;
    adminService.avisos()
      .then((lista) => { if (!cancelado) { setAvisos(lista); setErro(false); } })
      .catch(() => { if (!cancelado) setErro(true); });
    return () => {
      cancelado = true;
    };
  }, [versao]);

  async function publicar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!texto.trim()) return;
    setEnviando(true);
    try {
      const aviso = await adminService.publicarAviso(texto.trim());
      setAvisos((atuais) => [aviso, ...(atuais ?? [])]);
      setTexto("");
      notice("Aviso enviado para todos.");
    } catch (err) {
      notice(errorMessage(err, "Não foi possível enviar o aviso."));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Avisos" accent="Zoop" description="O que você escrever aqui chega a todos os tutores e profissionais no grupo Avisos Zoop, em Mensagens. Só a equipe escreve nesse grupo." />

      <form className="zoop-panel zoop-form-grid zoop-avisos__form zoop-reveal" onSubmit={publicar}>
        <label className="is-wide">
          <span>Novo aviso ({texto.length}/{MAX_TEXTO} caracteres)</span>
          <textarea value={texto} onChange={(event) => setTexto(event.target.value)} maxLength={MAX_TEXTO} rows={4} placeholder="Ex.: Novidade! Agora dá para criar grupos na comunidade." />
        </label>
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-primary-button" type="submit" disabled={enviando || !texto.trim()}><Send /> {enviando ? "Enviando..." : "Enviar para todos"}</button>
        </div>
      </form>

      <h2 className="zoop-perfil__titulo">Enviados</h2>
      {erro ? (
        <ErrorState message="Não foi possível carregar os avisos." onRetry={() => setVersao((atual) => atual + 1)} />
      ) : !avisos ? (
        <LoadingState label="Carregando avisos..." />
      ) : avisos.length === 0 ? (
        <EmptyState title="Nenhum aviso ainda" description="O primeiro aviso que você enviar aparece aqui." icon={<Megaphone />} />
      ) : (
        <ul className="zoop-avisos zoop-reveal">
          {avisos.map((aviso) => (
            <li className="zoop-panel" key={aviso.id}>
              <small>{formatShortDate(aviso.criadaEm)} às {formatTime(aviso.criadaEm)} · {aviso.autor.nome}</small>
              <p>{aviso.texto}</p>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
