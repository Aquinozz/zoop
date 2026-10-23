"use client";

import { useState } from "react";

/**
 * Gráficos dos relatórios, em HTML/CSS (sem biblioteca).
 * Tudo no verde das barras de "Serviços mais pedidos": no empilhado, concluídos nesse verde, em aberto num verde mais
 * claro e cancelados no mais claro, para as três partes se distinguirem pela claridade. A dica e a tabela dão os números.
 */
export const SERIES = [
  { key: "finalizados", label: "Concluídos", color: "var(--zoop-lime-strong)" },
  { key: "abertos", label: "Em aberto", color: "#8cc56a" },
  { key: "cancelados", label: "Cancelados", color: "#cfe6c0" },
] as const;

type SerieKey = (typeof SERIES)[number]["key"];
export type PontoEmpilhado = { rotulo: string } & Record<SerieKey, number>;

export function ChartLegend() {
  return (
    <ul className="zoop-chart-legend">
      {SERIES.map((serie) => (
        <li key={serie.key}><i style={{ background: serie.color }} aria-hidden="true" />{serie.label}</li>
      ))}
    </ul>
  );
}

/** Barras verticais empilhadas por período, com legenda, detalhe ao passar o mouse e tabela alternativa. */
export function StackedBars({ pontos, titulo }: { pontos: PontoEmpilhado[]; titulo: string }) {
  const [ativo, setAtivo] = useState<number | null>(null);
  const [tabela, setTabela] = useState(false);
  const totalDe = (ponto: PontoEmpilhado) => SERIES.reduce((soma, serie) => soma + ponto[serie.key], 0);
  const maximo = Math.max(1, ...pontos.map(totalDe));
  // Com muitos pontos, mostra só alguns rótulos no eixo para não encavalar.
  const passo = Math.ceil(pontos.length / 8);
  const detalhe = ativo != null ? pontos[ativo] : null;

  return (
    <div className="zoop-chart">
      <div className="zoop-chart__top">
        <ChartLegend />
        <button className="zoop-text-button" type="button" onClick={() => setTabela((value) => !value)} aria-pressed={tabela}>
          {tabela ? "Ver gráfico" : "Ver tabela"}
        </button>
      </div>

      {tabela ? (
        <div className="zoop-chart-table">
          <table>
            <caption className="sr-only">{titulo}</caption>
            <thead><tr><th scope="col">Período</th>{SERIES.map((serie) => <th scope="col" key={serie.key}>{serie.label}</th>)}<th scope="col">Total</th></tr></thead>
            <tbody>
              {pontos.map((ponto) => (
                <tr key={ponto.rotulo}><th scope="row">{ponto.rotulo}</th>{SERIES.map((serie) => <td key={serie.key}>{ponto[serie.key]}</td>)}<td>{totalDe(ponto)}</td></tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <>
          <p className="zoop-chart__detail" aria-live="polite">
            {detalhe
              ? <><strong>{detalhe.rotulo}</strong> · {totalDe(detalhe)} {totalDe(detalhe) === 1 ? "atendimento" : "atendimentos"} ({SERIES.map((serie) => `${detalhe[serie.key]} ${serie.label.toLowerCase()}`).join(", ")})</>
              : <>Passe o mouse ou toque em uma barra para ver os números. Maior valor do período: <strong>{maximo}</strong>.</>}
          </p>
          <div className="zoop-stacked-bars" role="img" aria-label={`${titulo}. Use "Ver tabela" para os valores exatos.`} onMouseLeave={() => setAtivo(null)}>
            {pontos.map((ponto, index) => (
              <button
                type="button"
                className={`zoop-stacked-bars__column ${ativo === index ? "is-active" : ""}`}
                onMouseEnter={() => setAtivo(index)}
                onFocus={() => setAtivo(index)}
                onBlur={() => setAtivo(null)}
                onClick={() => setAtivo(index)}
                aria-label={`${ponto.rotulo}: ${totalDe(ponto)} atendimentos`}
                key={ponto.rotulo}
              >
                <span className="zoop-stacked-bars__stack">
                  {[...SERIES].reverse().map((serie) => ponto[serie.key] > 0 && (
                    <i key={serie.key} style={{ height: `${(ponto[serie.key] / maximo) * 100}%`, background: serie.color }} />
                  ))}
                </span>
                <small>{index % passo === 0 ? ponto.rotulo : ""}</small>
              </button>
            ))}
          </div>
        </>
      )}
    </div>
  );
}

/** Barras horizontais de uma única série, no verde padrão, com o valor escrito ao lado de cada barra. */
export function HorizontalBars({ itens, vazio }: { itens: { label: string; total: number }[]; vazio: string }) {
  const maximo = Math.max(1, ...itens.map((item) => item.total));
  if (!itens.some((item) => item.total > 0)) return <p className="zoop-form-hint">{vazio}</p>;
  return (
    <ul className="zoop-hbars">
      {itens.map((item) => (
        <li key={item.label}>
          <span title={item.label}>{item.label}</span>
          <div><i style={{ width: `${(item.total / maximo) * 100}%` }} /></div>
          <strong>{item.total}</strong>
        </li>
      ))}
    </ul>
  );
}
