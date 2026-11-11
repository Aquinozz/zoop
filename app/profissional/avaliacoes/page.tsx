"use client";

import { type FormEvent, useCallback, useEffect, useMemo, useState } from "react";
import { MessageCircle, Pencil, Reply, Star, TrendingUp, Users } from "lucide-react";

import { Bar, EmptyState, ErrorState, IconBadge, LoadingState, PageIntro, PersonAvatar, StarRating, TiltCard } from "@/components/zoop/ui";
import { reviewService } from "@/lib/services";
import { capitalize, errorMessage, formatShortDate, initialsOf, parseBackendDate } from "@/lib/format";
import type { ReviewResponseDto } from "@/lib/types";

type Filter = "Todas" | "Com comentário" | "Notas até 3";
type Sort = "recentes" | "antigas" | "maior" | "menor";

const formatAverage = (value: number | null) => (value != null ? value.toFixed(1).replace(".", ",") : "—");

/** Resposta pública à avaliação: aparece no perfil, abaixo do comentário do tutor. */
function Resposta({ review, onSalva }: { review: ReviewResponseDto; onSalva: (review: ReviewResponseDto) => void }) {
  const [editando, setEditando] = useState(false);
  const [texto, setTexto] = useState(review.resposta ?? "");
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");

  async function salvar(event: FormEvent) {
    event.preventDefault();
    setSalvando(true);
    setErro("");
    try {
      onSalva(await reviewService.responder(review.id, texto));
      setEditando(false);
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível salvar a resposta."));
    } finally {
      setSalvando(false);
    }
  }

  if (!editando) {
    return review.resposta ? (
      <div className="zoop-review-resposta">
        <strong>Sua resposta</strong>
        <p>{review.resposta}</p>
        <button className="zoop-text-button" type="button" onClick={() => { setTexto(review.resposta ?? ""); setEditando(true); }}><Pencil /> Editar</button>
      </div>
    ) : (
      <button className="zoop-text-button" type="button" onClick={() => setEditando(true)}><Reply /> Responder</button>
    );
  }

  return (
    <form className="zoop-review-resposta" onSubmit={salvar}>
      <label htmlFor={`resposta-${review.id}`}>Resposta pública</label>
      <textarea id={`resposta-${review.id}`} rows={3} maxLength={500} value={texto} onChange={(event) => setTexto(event.target.value)} autoFocus />
      {erro && <p className="zoop-auth-error" role="alert">{erro}</p>}
      <div>
        <button className="zoop-primary-button" type="submit" disabled={salvando}>{salvando ? "Salvando..." : texto.trim() ? "Publicar resposta" : "Apagar resposta"}</button>
        <button className="zoop-text-button" type="button" onClick={() => setEditando(false)}>Cancelar</button>
      </div>
    </form>
  );
}

export default function ReviewsPage() {
  const [reviews, setReviews] = useState<ReviewResponseDto[] | null>(null);
  const [error, setError] = useState(false);
  const [filter, setFilter] = useState<Filter>("Todas");
  const [sort, setSort] = useState<Sort>("recentes");

  const load = useCallback(() => {
    reviewService.listar().then((data) => { setReviews(data); setError(false); }).catch(() => setError(true));
  }, []);

  useEffect(load, [load]);

  const list = useMemo(() => reviews ?? [], [reviews]);

  const visible = useMemo(() => {
    const filtered = list.filter((review) => {
      if (filter === "Com comentário") return !!review.comentario?.trim();
      if (filter === "Notas até 3") return review.nota <= 3;
      return true;
    });
    const time = (review: ReviewResponseDto) => parseBackendDate(review.dataCriacao).getTime();
    return [...filtered].sort((a, b) => {
      if (sort === "antigas") return time(a) - time(b);
      if (sort === "maior") return b.nota - a.nota || time(b) - time(a);
      if (sort === "menor") return a.nota - b.nota || time(b) - time(a);
      return time(b) - time(a);
    });
  }, [filter, list, sort]);

  const average = useMemo(
    () => (list.length ? list.reduce((sum, review) => sum + review.nota, 0) / list.length : null),
    [list],
  );

  const distribution = useMemo(() => {
    const counts = [0, 0, 0, 0, 0];
    list.forEach((review) => { counts[Math.min(4, Math.max(0, review.nota - 1))] += 1; });
    const max = Math.max(1, ...counts);
    return counts.map((count, index) => ({ stars: index + 1, count, value: Math.round((count / max) * 100) })).reverse();
  }, [list]);

  // Média por mês (últimos 6 meses com avaliações).
  const monthly = useMemo(() => {
    const groups = new Map<string, { label: string; total: number; count: number; order: number }>();
    list.forEach((review) => {
      const date = parseBackendDate(review.dataCriacao);
      const key = `${date.getFullYear()}-${date.getMonth()}`;
      const group = groups.get(key) ?? {
        label: capitalize(date.toLocaleDateString("pt-BR", { month: "short", year: "2-digit" }).replace(".", "")),
        total: 0,
        count: 0,
        order: date.getFullYear() * 12 + date.getMonth(),
      };
      group.total += review.nota;
      group.count += 1;
      groups.set(key, group);
    });
    return Array.from(groups.values()).sort((a, b) => a.order - b.order).slice(-6);
  }, [list]);

  const withComment = list.filter((review) => review.comentario?.trim()).length;

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Avaliações" description="Veja o que os tutores dizem sobre seus atendimentos." />
      <section className="zoop-review-metrics zoop-reveal">
        <TiltCard className="zoop-panel zoop-rating-summary">
          <IconBadge><Star /></IconBadge>
          <div>
            <span>Sua reputação na Zoop</span>
            <strong>{formatAverage(average)}</strong>
            {average != null ? <StarRating value={average} /> : <span className="zoop-stars zoop-stars__empty">★★★★★</span>}
            <small>{list.length} {list.length === 1 ? "avaliação" : "avaliações"}</small>
          </div>
        </TiltCard>
        <TiltCard className="zoop-panel zoop-rating-distribution">
          <h2>Distribuição das notas</h2>
          {distribution.map(({ stars, count, value }) => <div key={stars}><span>{stars} {stars === 1 ? "estrela" : "estrelas"}</span><Bar value={value} color={stars >= 4 ? "green" : stars === 3 ? "gold" : "soft"} /><strong>{count}</strong></div>)}
        </TiltCard>
        <TiltCard className="zoop-panel zoop-rating-monthly">
          <h2>Média por mês</h2>
          {monthly.length ? (
            <div className="zoop-monthly-bars" role="img" aria-label={`Média mensal: ${monthly.map((month) => `${month.label} ${formatAverage(month.total / month.count)}`).join(", ")}`}>
              {monthly.map((month) => {
                const avg = month.total / month.count;
                return (
                  <div key={month.label} title={`${month.count} ${month.count === 1 ? "avaliação" : "avaliações"}`}>
                    <strong>{formatAverage(avg)}</strong>
                    <span style={{ height: `${(avg / 5) * 100}%` }} />
                    <small>{month.label}</small>
                  </div>
                );
              })}
            </div>
          ) : (
            <p className="zoop-form-hint"><TrendingUp /> A evolução aparece quando você receber avaliações.</p>
          )}
        </TiltCard>
      </section>

      <div className="zoop-review-toolbar zoop-reveal">
        <div className="zoop-tabs">{(["Todas", "Com comentário", "Notas até 3"] as Filter[]).map((item) => <button className={filter === item ? "is-active" : ""} type="button" onClick={() => setFilter(item)} key={item}>{item}</button>)}</div>
        <select className="zoop-select" aria-label="Ordenar avaliações" value={sort} onChange={(event) => setSort(event.target.value as Sort)}>
          <option value="recentes">Mais recentes</option>
          <option value="antigas">Mais antigas</option>
          <option value="maior">Maior nota</option>
          <option value="menor">Menor nota</option>
        </select>
      </div>

      <div className="zoop-reviews-layout">
        <section className="zoop-review-list zoop-reveal">
          {error && <div className="zoop-panel"><ErrorState message="Não foi possível carregar as avaliações." onRetry={load} /></div>}
          {!error && reviews === null && <div className="zoop-panel"><LoadingState label="Carregando avaliações..." /></div>}
          {!error && reviews !== null && visible.map((review, index) => (
            <article className="zoop-panel zoop-review-card" key={review.id}>
              <PersonAvatar initials={initialsOf(review.tutorNome)} name={review.tutorNome} tone={index % 2 ? "gold" : "rose"} size="lg" photoUrl={review.tutorFotoUrl} />
              <div className="zoop-review-card__copy">
                <h2>{review.tutorNome}</h2>
                <p>{formatShortDate(review.dataCriacao)}{review.agendamentoId ? ` · atendimento #${review.agendamentoId}` : ""}</p>
                <StarRating value={review.nota} />
                <blockquote>{review.comentario || "Sem comentário escrito."}</blockquote>
                <Resposta review={review} onSalva={(salva) => setReviews((atual) => atual?.map((item) => (item.id === salva.id ? salva : item)) ?? null)} />
              </div>
            </article>
          ))}
          {!error && reviews !== null && !visible.length && (
            <div className="zoop-panel">
              <EmptyState
                title={list.length ? "Nenhuma avaliação neste filtro" : "Nenhuma avaliação ainda"}
                description={list.length ? "Escolha outro filtro." : "Os tutores podem avaliar depois que você finaliza um atendimento na agenda."}
              />
            </div>
          )}
        </section>
        <aside className="zoop-panel zoop-review-insights zoop-reveal">
          <h2>Resumo</h2>
          <div><IconBadge><Users /></IconBadge><span><strong>{list.length}</strong><p>avaliações recebidas</p></span></div>
          <div><IconBadge><Star /></IconBadge><span><strong>{formatAverage(average)}</strong><p>nota média geral</p></span></div>
          <div><IconBadge><MessageCircle /></IconBadge><span><strong>{withComment}</strong><p>com comentário</p></span></div>
          <p><TrendingUp /> Finalize os atendimentos na agenda para que os tutores possam avaliar.</p>
        </aside>
      </div>
    </div>
  );
}
