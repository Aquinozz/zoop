"use client";

import { useEffect, useMemo, useState } from "react";
import { CalendarCheck, CalendarDays, CalendarX, Download, Star, Users } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { CORES_STATUS, HorizontalBars, StackedBars, type PontoEmpilhado } from "@/components/zoop/charts";
import { AnimatedNumber, EmptyState, ErrorState, IconBadge, LoadingState, PageIntro, TiltCard } from "@/components/zoop/ui";
import { errorMessage, statusLabel } from "@/lib/format";
import { atalhosPeriodo, formatarPeriodo, periodoDoAtalho, validarPeriodo, type AtalhoPeriodo } from "@/lib/periodo";
import { relatorioService } from "@/lib/services";
import type { Periodo, RelatorioProfissional } from "@/lib/types";

const percent = (value: number) => `${value.toFixed(1).replace(".", ",").replace(",0", "")}%`;

type Loaded = { key: string; data: RelatorioProfissional | null; error: string | null };

export default function ReportsPage() {
  const notice = useZoopNotice();
  const [atalho, setAtalho] = useState<AtalhoPeriodo | "personalizado">("mes");
  const [periodo, setPeriodo] = useState<Periodo>(() => periodoDoAtalho("mes"));
  const [rascunho, setRascunho] = useState<Periodo>(periodo);
  const [erroPeriodo, setErroPeriodo] = useState("");
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const [reload, setReload] = useState(0);
  const [exportando, setExportando] = useState(false);

  const requestKey = `${periodo.de}|${periodo.ate}|${reload}`;

  useEffect(() => {
    let cancelled = false;
    relatorioService
      .profissional(periodo)
      .then((data) => { if (!cancelled) setLoaded({ key: requestKey, data, error: null }); })
      .catch((err) => { if (!cancelled) setLoaded({ key: requestKey, data: null, error: errorMessage(err, "Não foi possível carregar o relatório.") }); });
    return () => { cancelled = true; };
  }, [periodo, requestKey]);

  const loading = loaded?.key !== requestKey;
  const relatorio = !loading ? loaded?.data ?? null : null;
  const erro = !loading ? loaded?.error ?? null : null;

  function escolherAtalho(id: AtalhoPeriodo) {
    const novo = periodoDoAtalho(id);
    setAtalho(id);
    setPeriodo(novo);
    setRascunho(novo);
    setErroPeriodo("");
  }

  function aplicarPersonalizado(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const problema = validarPeriodo(rascunho);
    if (problema) {
      setErroPeriodo(problema);
      return;
    }
    setErroPeriodo("");
    setAtalho("personalizado");
    setPeriodo(rascunho);
  }

  async function exportarCsv() {
    setExportando(true);
    try {
      const blob = await relatorioService.baixarCsv(periodo);
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `atendimentos-${periodo.de}-a-${periodo.ate}.csv`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      notice("Arquivo CSV gerado.");
    } catch {
      notice("Não foi possível exportar o CSV.");
    } finally {
      setExportando(false);
    }
  }

  const serie = useMemo<PontoEmpilhado[]>(() => (relatorio?.serie ?? []).map((ponto) => ({
    rotulo: ponto.rotulo,
    finalizados: ponto.finalizados,
    cancelados: ponto.cancelados,
    abertos: ponto.total - ponto.finalizados - ponto.cancelados,
  })), [relatorio]);

  const resumo = relatorio?.resumo;

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title="Relatórios"
        description="Acompanhe seus atendimentos, clientes e avaliações por período."
        action={<button className="zoop-primary-button zoop-report-export" type="button" onClick={exportarCsv} disabled={exportando || !resumo || resumo.total === 0}><Download /> {exportando ? "Gerando..." : "Exportar CSV"}</button>}
      />

      <section className="zoop-panel zoop-report-filters zoop-reveal" aria-label="Período do relatório">
        <div className="zoop-segmented-control" role="group" aria-label="Atalhos de período">
          {atalhosPeriodo.map((item) => (
            <button className={atalho === item.id ? "is-active" : ""} type="button" aria-pressed={atalho === item.id} onClick={() => escolherAtalho(item.id)} key={item.id}>{item.label}</button>
          ))}
        </div>
        <form onSubmit={aplicarPersonalizado}>
          <label><span>De</span><input type="date" value={rascunho.de} max={rascunho.ate} onChange={(event) => setRascunho((current) => ({ ...current, de: event.target.value }))} required /></label>
          <label><span>Até</span><input type="date" value={rascunho.ate} min={rascunho.de} onChange={(event) => setRascunho((current) => ({ ...current, ate: event.target.value }))} required /></label>
          <button className="zoop-secondary-button" type="submit">Aplicar</button>
        </form>
        {erroPeriodo && <p className="zoop-auth-error" role="alert">{erroPeriodo}</p>}
        <p className="zoop-form-hint"><CalendarDays /> Período exibido: <strong>{formatarPeriodo(periodo)}</strong></p>
      </section>

      {loading && <div className="zoop-panel"><LoadingState label="Carregando relatório..." /></div>}
      {erro && <div className="zoop-panel"><ErrorState message={erro} onRetry={() => setReload((value) => value + 1)} /></div>}

      {relatorio && resumo && (
        <>
          <section className="zoop-metric-grid zoop-metric-grid--four zoop-reveal">
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarDays /></IconBadge><div><span>Atendimentos</span><strong><AnimatedNumber value={resumo.total} /></strong><small>{resumo.pendentes} em aberto · {resumo.domiciliares} domiciliares</small></div></TiltCard>
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarCheck /></IconBadge><div><span>Concluídos</span><strong><AnimatedNumber value={resumo.finalizados} /></strong><small>{percent(resumo.taxaConclusao)} do total</small></div></TiltCard>
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><CalendarX /></IconBadge><div><span>Cancelados</span><strong><AnimatedNumber value={resumo.cancelados} /></strong><small>{percent(resumo.taxaCancelamento)} do total</small></div></TiltCard>
            <TiltCard className="zoop-panel zoop-metric-card"><IconBadge><Users /></IconBadge><div><span>Clientes atendidos</span><strong><AnimatedNumber value={resumo.clientesAtendidos} /></strong><small>{resumo.clientesNovos} {resumo.clientesNovos === 1 ? "novo" : "novos"} · {resumo.petsAtendidos} {resumo.petsAtendidos === 1 ? "pet" : "pets"}</small></div></TiltCard>
          </section>

          {resumo.total === 0 ? (
            <div className="zoop-panel zoop-reveal">
              <EmptyState title="Nenhum atendimento neste período" description="Escolha outro período para ver os gráficos e exportar os dados." />
            </div>
          ) : (
            <>
              <section className="zoop-panel zoop-report-card zoop-reveal">
                <div className="zoop-panel__heading"><div><span className="zoop-eyebrow">{relatorio.periodo.granularidade === "DIA" ? "Por dia" : "Por mês"}</span><h2>Atendimentos no período</h2></div></div>
                <StackedBars pontos={serie} titulo={`Atendimentos ${relatorio.periodo.granularidade === "DIA" ? "por dia" : "por mês"}, de ${formatarPeriodo(periodo)}`} />
              </section>

              <div className="zoop-report-grid">
                <section className="zoop-panel zoop-report-card zoop-reveal">
                  <div className="zoop-panel__heading"><h2>Serviços mais pedidos</h2></div>
                  <HorizontalBars itens={relatorio.porServico.map((item) => ({ label: item.servico, total: item.total }))} vazio="Nenhum serviço no período." />
                </section>
                <section className="zoop-panel zoop-report-card zoop-reveal">
                  <div className="zoop-panel__heading"><h2>Situação dos atendimentos</h2></div>
                  <HorizontalBars itens={relatorio.porStatus.map((item) => ({ label: statusLabel(item.status), total: item.total, cor: CORES_STATUS[item.status] }))} vazio="Nenhum atendimento no período." />
                </section>
                <section className="zoop-panel zoop-report-card zoop-reveal">
                  <div className="zoop-panel__heading"><h2>Clientes mais frequentes</h2></div>
                  <HorizontalBars itens={relatorio.topClientes.map((item) => ({ label: item.tutorNome, total: item.total }))} vazio="Nenhum cliente no período." />
                </section>
                <section className="zoop-panel zoop-report-card zoop-reveal">
                  <div className="zoop-panel__heading">
                    <h2>Avaliações recebidas</h2>
                    <span className="zoop-report-rating"><Star fill="currentColor" /> {resumo.notaMedia != null ? resumo.notaMedia.toFixed(1).replace(".", ",") : "—"} <small>({resumo.totalAvaliacoes})</small></span>
                  </div>
                  <HorizontalBars itens={relatorio.distribuicaoNotas.map((item) => ({ label: `${item.nota} ${item.nota === 1 ? "estrela" : "estrelas"}`, total: item.total }))} vazio="Nenhuma avaliação recebida no período." />
                </section>
              </div>
            </>
          )}
        </>
      )}
    </div>
  );
}
