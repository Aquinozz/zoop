"use client";

import { Suspense, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { CreditCard, ExternalLink, ShieldCheck } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { ErrorState, LoadingState, PageIntro, StatusPill } from "@/components/zoop/ui";
import { errorMessage, formatShortDate } from "@/lib/format";
import { assinaturaService } from "@/lib/services";
import type { Assinatura, AssinaturaStatus } from "@/lib/types";

const rotulos: Record<AssinaturaStatus, string> = {
  ISENTO: "Isento de mensalidade",
  PENDENTE: "Aguardando assinatura",
  EM_TESTE: "Período de teste",
  ATIVA: "Ativa",
  ATRASADA: "Pagamento pendente",
  CANCELADA: "Cancelada",
};
const tons = { ISENTO: "neutral", PENDENTE: "warning", EM_TESTE: "info", ATIVA: "success", ATRASADA: "warning", CANCELADA: "neutral" } as const;

/** Depois do pagamento o Stripe avisa o servidor por webhook; a tela consulta por alguns segundos até a liberação chegar. */
const TENTATIVAS_APOS_PAGAR = 15;
const INTERVALO = 2000;

function explicacao(assinatura: Assinatura) {
  const ate = assinatura.validaAte ? formatShortDate(assinatura.validaAte) : null;
  switch (assinatura.status) {
    case "ISENTO":
      return "Sua conta não é cobrada. Seu perfil aparece na busca e você recebe agendamentos normalmente.";
    case "PENDENTE":
      return "Para aparecer na busca, receber agendamentos e usar o painel, assine a mensalidade. O pagamento é feito em uma página segura do Stripe.";
    case "EM_TESTE":
      return assinatura.cancelaNoFimDoPeriodo
        ? `Você cancelou a assinatura. O acesso continua até o fim do teste${ate ? `, em ${ate}` : ""}.`
        : `Você está no período de teste${ate ? ` até ${ate}; a primeira cobrança acontece nessa data` : ""}.`;
    case "ATIVA":
      return assinatura.cancelaNoFimDoPeriodo
        ? `Você cancelou a assinatura. O acesso continua até o fim do período pago${ate ? `, em ${ate}` : ""}.`
        : `Sua mensalidade está em dia${ate ? `. Próxima cobrança em ${ate}` : ""}.`;
    case "ATRASADA":
      return "Não conseguimos cobrar a mensalidade. Atualize a forma de pagamento para liberar o painel e voltar a aparecer na busca.";
    case "CANCELADA":
      return "Sua assinatura foi encerrada. Assine de novo para voltar a aparecer na busca e receber agendamentos.";
  }
}

function AssinaturaConteudo() {
  const notice = useZoopNotice();
  const retorno = useSearchParams().get("retorno");
  const [assinatura, setAssinatura] = useState<Assinatura | null>(null);
  const [erro, setErro] = useState(false);
  const [tentativa, setTentativa] = useState(0);
  const [abrindo, setAbrindo] = useState(false);
  const estavaBloqueado = assinatura !== null && !assinatura.emDia;
  const aguardando = retorno === "sucesso" && estavaBloqueado && tentativa < TENTATIVAS_APOS_PAGAR;

  useEffect(() => {
    let cancelado = false;
    assinaturaService.situacao()
      .then((dados) => {
        if (cancelado) return;
        // Liberado depois do pagamento: recarrega para o painel inteiro voltar ao menu.
        if (dados.emDia && retorno === "sucesso" && tentativa > 0) window.location.assign("/profissional");
        setAssinatura(dados);
        setErro(false);
      })
      .catch(() => { if (!cancelado) setErro(true); });
    return () => {
      cancelado = true;
    };
  }, [tentativa, retorno]);

  useEffect(() => {
    if (!aguardando) return;
    const timer = window.setTimeout(() => setTentativa((atual) => atual + 1), INTERVALO);
    return () => window.clearTimeout(timer);
  }, [aguardando, tentativa]);

  async function ir(destino: () => Promise<string>) {
    setAbrindo(true);
    try {
      window.location.assign(await destino());
    } catch (err) {
      notice(errorMessage(err, "Não foi possível abrir a página de pagamento."));
      setAbrindo(false);
    }
  }

  if (erro) return <ErrorState message="Não foi possível carregar sua assinatura." onRetry={() => setTentativa((atual) => atual + 1)} />;
  if (!assinatura) return <LoadingState label="Carregando assinatura..." />;

  const podeAssinar = assinatura.cobrancaLigada && (assinatura.status === "PENDENTE" || assinatura.status === "CANCELADA" || (assinatura.status === "ATRASADA" && !assinatura.podeGerenciar));

  return (
    <section className="zoop-panel zoop-assinatura zoop-reveal">
      <div className="zoop-panel__heading"><h2>Mensalidade</h2><StatusPill tone={tons[assinatura.status]}>{rotulos[assinatura.status]}</StatusPill></div>
      <p>{explicacao(assinatura)}</p>

      {aguardando && <p className="zoop-assinatura__aviso" role="status">Pagamento recebido. Estamos confirmando com o Stripe; isso leva alguns segundos...</p>}
      {retorno === "sucesso" && estavaBloqueado && !aguardando && <p className="zoop-assinatura__aviso" role="status">A confirmação ainda não chegou. Atualize a página em instantes; se continuar assim, fale com o suporte.</p>}
      {retorno === "cancelado" && !assinatura.emDia && <p className="zoop-assinatura__aviso" role="status">O pagamento não foi concluído. Você pode tentar de novo quando quiser.</p>}
      {!assinatura.cobrancaLigada && assinatura.status !== "ISENTO" && <p className="zoop-assinatura__aviso">A cobrança não está configurada neste ambiente.</p>}

      <div className="zoop-assinatura__acoes">
        {podeAssinar && <button className="zoop-primary-button" type="button" disabled={abrindo} onClick={() => ir(assinaturaService.checkout)}><CreditCard /> {abrindo ? "Abrindo..." : "Assinar agora"}</button>}
        {assinatura.cobrancaLigada && assinatura.podeGerenciar && (
          <button className={assinatura.status === "ATRASADA" ? "zoop-primary-button" : "zoop-secondary-button"} type="button" disabled={abrindo} onClick={() => ir(assinaturaService.portal)}>
            <ExternalLink /> {assinatura.status === "ATRASADA" ? "Atualizar pagamento" : "Gerenciar pagamento"}
          </button>
        )}
      </div>
      <small><ShieldCheck /> O pagamento, a troca de cartão e o cancelamento acontecem no Stripe. A Zoop não recebe nem guarda os dados do seu cartão.</small>
    </section>
  );
}

export default function AssinaturaPage() {
  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Assinatura" description="A mensalidade mantém seu perfil na busca e libera agendamentos e mensagens." />
      <Suspense fallback={<LoadingState />}>
        <AssinaturaConteudo />
      </Suspense>
    </div>
  );
}
