"use client";

import { useEffect, useState } from "react";
import { Bell } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { ApagarTodas, ItemNotificacao } from "@/components/zoop/notificacoes";
import { EmptyState, ErrorState, LoadingState, PageIntro } from "@/components/zoop/ui";
import { errorMessage } from "@/lib/format";
import { notificacaoService } from "@/lib/services";
import type { Notificacao, Pagina } from "@/lib/types";

export default function NotificacoesPage() {
  const notice = useZoopNotice();
  const [pagina, setPagina] = useState(0);
  const [versao, setVersao] = useState(0);
  const [dados, setDados] = useState<Pagina<Notificacao> | null>(null);
  const [erro, setErro] = useState(false);

  useEffect(() => {
    let cancelado = false;
    notificacaoService.todas(pagina)
      .then((resultado) => {
        if (cancelado) return;
        setDados(resultado);
        setErro(false);
        if (resultado.itens.some((item) => !item.lida)) notificacaoService.marcarLidas().catch(() => undefined);
      })
      .catch(() => { if (!cancelado) setErro(true); });
    return () => {
      cancelado = true;
    };
  }, [pagina, versao]);

  async function apagar(item: Notificacao) {
    try {
      await notificacaoService.apagar(item.id);
      // Na última página, apagar o único item volta para a anterior.
      if (dados?.itens.length === 1 && pagina > 0) setPagina(pagina - 1);
      else setVersao((atual) => atual + 1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível apagar a notificação."));
    }
  }

  async function apagarTodas() {
    try {
      await notificacaoService.apagarTodas();
      notice("Notificações apagadas.");
      setPagina(0);
      setVersao((atual) => atual + 1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível apagar as notificações."));
    }
  }

  return (
    <div className="zoop-page zoop-notificacoes-pagina zoop-stagger">
      <PageIntro title="Notificações" description="Todos os avisos da sua conta, do mais novo para o mais antigo." action={dados && dados.total > 0 ? <ApagarTodas onConfirmar={apagarTodas} /> : undefined} />

      {erro ? (
        <ErrorState message="Não foi possível carregar as notificações." onRetry={() => setVersao((atual) => atual + 1)} />
      ) : !dados ? (
        <LoadingState label="Carregando notificações..." />
      ) : dados.total === 0 ? (
        <EmptyState title="Nenhuma notificação" description="Avisos sobre agendamentos, avaliações, comunidade e assinatura aparecem aqui." icon={<Bell />} />
      ) : (
        <>
          <section className="zoop-panel zoop-reveal" aria-label={`${dados.total} notificações`}>
            <ul className="zoop-notificacoes-lista">
              {dados.itens.map((item) => <ItemNotificacao item={item} onApagar={apagar} key={item.id} />)}
            </ul>
          </section>
          {dados.totalPaginas > 1 && (
            <nav className="zoop-pagination" aria-label="Páginas de notificações">
              <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina - 1)} disabled={pagina === 0}>Anterior</button>
              <span>Página {pagina + 1} de {dados.totalPaginas} · {dados.total} notificações</span>
              <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina + 1)} disabled={pagina + 1 >= dados.totalPaginas}>Próxima</button>
            </nav>
          )}
        </>
      )}
    </div>
  );
}
