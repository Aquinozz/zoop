"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Bookmark, Flag, HandHeart, MessageCircle, MessagesSquare, PartyPopper, Pencil, ThumbsUp, Trash2 } from "lucide-react";

import { useAuth } from "@/lib/auth";
import { errorMessage, formatDateTime, formatPrestadorType, initialsOf } from "@/lib/format";
import { comunidadeService } from "@/lib/services";
import type { ComunidadeAutor, ComunidadeComentario, ComunidadePost, Pagina, PostTipo, ReacaoTipo } from "@/lib/types";
import { useZoopNotice } from "./app-shell";
import { EmptyState, ErrorState, LoadingState, Modal, PersonAvatar, PetAvatar, StatusPill } from "./ui";

export const MAX_COMENTARIO = 1000;
export const MAX_MOTIVO = 500;
export const MAX_TEXTO_POST = 2000;

export const tiposDePost: Record<PostTipo, string> = { RELATO: "Relato", CONQUISTA: "Conquista", DUVIDA: "Dúvida" };
const reacoes: { tipo: ReacaoTipo; label: string; icon: typeof ThumbsUp }[] = [
  { tipo: "GOSTEI", label: "Gostei", icon: ThumbsUp },
  { tipo: "AJUDOU", label: "Ajudou", icon: HandHeart },
  { tipo: "PARABENS", label: "Parabéns", icon: PartyPopper },
];

type Alvo = { postId?: number; comentarioId?: number; conversaId?: number };

/** Profissionais abrem o perfil público de atendimento; os demais, o perfil da comunidade. */
export function perfilHref(autor: ComunidadeAutor) {
  return autor.tipo ? `/profissionais/${autor.id}` : `/comunidade/perfil/${autor.id}`;
}

export function papelDe(autor: ComunidadeAutor) {
  return autor.equipe ? "Moderação" : autor.tipo ? formatPrestadorType(autor.tipo) : "Tutor(a)";
}

/**
 * Foto protegida (publicação ou chat): buscada com o token e exibida por um endereço `blob:` temporário.
 * `carregar` precisa ser uma função estável, como `chatService.midia`.
 */
export function FotoPrivada({ arquivo, alt, carregar = comunidadeService.midia }: { arquivo: string; alt: string; carregar?: (arquivo: string) => Promise<Blob> }) {
  const [url, setUrl] = useState<string | null>(null);

  useEffect(() => {
    let cancelado = false;
    let objectUrl: string | undefined;
    carregar(arquivo).then((blob) => {
      if (cancelado) return;
      objectUrl = URL.createObjectURL(blob);
      setUrl(objectUrl);
    }).catch(() => undefined);
    return () => {
      cancelado = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [arquivo, carregar]);

  // eslint-disable-next-line @next/next/no-img-element
  return url ? <img src={url} alt={alt} /> : <span className="zoop-post__foto-vazia" role="img" aria-label="Carregando foto" />;
}

export function Autor({ autor, quando }: { autor: ComunidadeAutor; quando: string }) {
  return (
    <div className="zoop-post__autor">
      <PersonAvatar initials={initialsOf(autor.nome)} name={autor.nome} tone={autor.tipo ? "teal" : autor.equipe ? "green" : "rose"} size="sm" photoUrl={autor.fotoUrl} />
      <span>
        <Link href={perfilHref(autor)}><strong>{autor.nome}</strong></Link>
        <small>{papelDe(autor)} · {formatDateTime(quando)}</small>
      </span>
    </div>
  );
}

function Comentarios({ post, isAdmin, onDenunciar, onTotal }: { post: ComunidadePost; isAdmin: boolean; onDenunciar: (alvo: Alvo) => void; onTotal: (delta: number) => void }) {
  const notice = useZoopNotice();
  const [lista, setLista] = useState<ComunidadeComentario[] | null>(null);
  const [texto, setTexto] = useState("");
  const [enviando, setEnviando] = useState(false);

  useEffect(() => {
    let cancelado = false;
    comunidadeService.comentarios(post.id).then((dados) => { if (!cancelado) setLista(dados); }).catch(() => { if (!cancelado) setLista([]); });
    return () => {
      cancelado = true;
    };
  }, [post.id]);

  async function comentar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!texto.trim()) return;
    setEnviando(true);
    try {
      const novo = await comunidadeService.comentar(post.id, texto.trim());
      setLista((atual) => [...(atual ?? []), novo]);
      setTexto("");
      onTotal(1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível comentar."));
    } finally {
      setEnviando(false);
    }
  }

  async function excluir(id: number) {
    try {
      await comunidadeService.excluirComentario(id);
      setLista((atual) => (atual ?? []).filter((item) => item.id !== id));
      onTotal(-1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível excluir o comentário."));
    }
  }

  return (
    <div className="zoop-post__comentarios">
      {lista === null ? <LoadingState label="Carregando comentários..." /> : lista.map((comentario) => (
        <article key={comentario.id}>
          <Autor autor={comentario.autor} quando={comentario.criadoEm} />
          <p>{comentario.texto}</p>
          <div>
            {!comentario.meu && <button className="zoop-text-button" type="button" onClick={() => onDenunciar({ comentarioId: comentario.id })}><Flag /> Denunciar</button>}
            {(comentario.meu || isAdmin) && <button className="zoop-text-button" type="button" onClick={() => excluir(comentario.id)}><Trash2 /> Excluir</button>}
          </div>
        </article>
      ))}
      {post.status === "PUBLICADO" && (
        <form onSubmit={comentar}>
          <input value={texto} onChange={(event) => setTexto(event.target.value)} maxLength={MAX_COMENTARIO} placeholder={`Escreva um comentário (até ${MAX_COMENTARIO} caracteres)`} aria-label={`Escreva um comentário, até ${MAX_COMENTARIO} caracteres`} />
          <button className="zoop-secondary-button" type="submit" disabled={enviando || !texto.trim()}>Comentar</button>
        </form>
      )}
    </div>
  );
}

function PostCard({ post, isAdmin, onChange, onRemovido, onDenunciar }: { post: ComunidadePost; isAdmin: boolean; onChange: (post: ComunidadePost) => void; onRemovido: () => void; onDenunciar: (alvo: Alvo) => void }) {
  const notice = useZoopNotice();
  const [aberto, setAberto] = useState(false);
  /** Texto e tipo em edição; nulo quando a publicação não está sendo editada. */
  const [edicao, setEdicao] = useState<{ texto: string; tipo: PostTipo } | null>(null);
  const [salvandoEdicao, setSalvandoEdicao] = useState(false);

  async function alternarSalvo() {
    onChange({ ...post, salvo: !post.salvo });
    try {
      await comunidadeService.salvar(post.id, !post.salvo);
    } catch (err) {
      onChange(post);
      notice(errorMessage(err, "Não foi possível salvar a publicação."));
    }
  }

  async function salvarEdicao(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!edicao || !edicao.texto.trim()) return;
    setSalvandoEdicao(true);
    try {
      const editado = await comunidadeService.editar(post.id, { texto: edicao.texto.trim(), tipo: edicao.tipo });
      // A resposta não traz reações nem comentários: aproveita só o que a edição muda.
      onChange({ ...post, texto: editado.texto, tipo: editado.tipo, editadoEm: editado.editadoEm });
      setEdicao(null);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível editar a publicação."));
    } finally {
      setSalvandoEdicao(false);
    }
  }

  async function reagir(tipo: ReacaoTipo) {
    const nova = post.minhaReacao === tipo ? null : tipo;
    const contagem = { ...post.reacoes };
    if (post.minhaReacao) contagem[post.minhaReacao] = (contagem[post.minhaReacao] ?? 1) - 1;
    if (nova) contagem[nova] = (contagem[nova] ?? 0) + 1;
    onChange({ ...post, reacoes: contagem, minhaReacao: nova });
    try {
      await comunidadeService.reagir(post.id, nova);
    } catch (err) {
      onChange(post);
      notice(errorMessage(err, "Não foi possível registrar a reação."));
    }
  }

  async function excluir() {
    try {
      await comunidadeService.excluir(post.id);
      notice("Publicação excluída.");
      onRemovido();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível excluir a publicação."));
    }
  }

  return (
    <article className="zoop-panel zoop-post zoop-reveal">
      <header>
        <Autor autor={post.autor} quando={post.criadoEm} />
        <StatusPill tone={post.tipo === "DUVIDA" ? "info" : post.tipo === "CONQUISTA" ? "success" : "neutral"}>{tiposDePost[post.tipo]}</StatusPill>
      </header>
      {post.status !== "PUBLICADO" && (
        <p className="zoop-post__moderacao" role="status">
          <strong>{post.status === "OCULTO" ? "Ocultada pela moderação" : "Removida pela moderação"}</strong>
          {post.motivoModeracao && <> — {post.motivoModeracao}</>}
        </p>
      )}
      {post.pet && <p className="zoop-post__pet"><PetAvatar size="sm" name={post.pet.nome} photoUrl={post.pet.fotoUrl} /> {post.pet.nome} · {post.pet.especie}</p>}
      {edicao ? (
        <form className="zoop-post__edicao" onSubmit={salvarEdicao}>
          <textarea value={edicao.texto} onChange={(event) => setEdicao({ ...edicao, texto: event.target.value })} maxLength={MAX_TEXTO_POST} rows={4} aria-label="Texto da publicação" required />
          <div>
            <select value={edicao.tipo} onChange={(event) => setEdicao({ ...edicao, tipo: event.target.value as PostTipo })} aria-label="Tipo da publicação">
              {(Object.keys(tiposDePost) as PostTipo[]).map((item) => <option key={item} value={item}>{tiposDePost[item]}</option>)}
            </select>
            <small>{edicao.texto.length}/{MAX_TEXTO_POST} caracteres</small>
            <button className="zoop-secondary-button" type="button" onClick={() => setEdicao(null)}>Cancelar</button>
            <button className="zoop-primary-button" type="submit" disabled={salvandoEdicao || !edicao.texto.trim()}>{salvandoEdicao ? "Salvando..." : "Salvar"}</button>
          </div>
        </form>
      ) : (
        <p className="zoop-post__texto">{post.texto}{post.editadoEm && <small> (editada)</small>}</p>
      )}
      {post.fotos.length > 0 && (
        <div className={`zoop-post__fotos zoop-post__fotos--${post.fotos.length}`}>
          {post.fotos.map((arquivo, index) => <FotoPrivada key={arquivo} arquivo={arquivo} alt={`Foto ${index + 1} da publicação de ${post.autor.nome}`} />)}
        </div>
      )}
      <div className="zoop-post__acoes">
        {post.status === "PUBLICADO" && reacoes.map(({ tipo, label, icon: Icon }) => (
          <button className={post.minhaReacao === tipo ? "is-active" : ""} type="button" aria-pressed={post.minhaReacao === tipo} onClick={() => reagir(tipo)} key={tipo}>
            <Icon /> {label}{post.reacoes[tipo] ? ` · ${post.reacoes[tipo]}` : ""}
          </button>
        ))}
        <button type="button" aria-expanded={aberto} onClick={() => setAberto(!aberto)}><MessageCircle /> Comentários{post.comentarios ? ` · ${post.comentarios}` : ""}</button>
        <span />
        {post.status === "PUBLICADO" && <button className={post.salvo ? "is-active" : ""} type="button" aria-pressed={post.salvo} onClick={alternarSalvo}><Bookmark /> {post.salvo ? "Salvo" : "Salvar"}</button>}
        {post.meu && post.status === "PUBLICADO" && !edicao && <button type="button" onClick={() => setEdicao({ texto: post.texto, tipo: post.tipo })}><Pencil /> Editar</button>}
        {!post.meu && post.status === "PUBLICADO" && <button type="button" onClick={() => onDenunciar({ postId: post.id })}><Flag /> Denunciar</button>}
        {(post.meu || isAdmin) && post.status !== "REMOVIDO" && <button type="button" onClick={excluir}><Trash2 /> Excluir</button>}
      </div>
      {aberto && <Comentarios post={post} isAdmin={isAdmin} onDenunciar={onDenunciar} onTotal={(delta) => onChange({ ...post, comentarios: post.comentarios + delta })} />}
    </article>
  );
}

export function DenunciaModal({ alvo, onClose }: { alvo: Alvo; onClose: () => void }) {
  const notice = useZoopNotice();
  const [motivo, setMotivo] = useState("");

  async function enviar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!motivo.trim()) return;
    try {
      await comunidadeService.denunciar(alvo, motivo.trim());
      notice("Denúncia enviada. A equipe vai analisar.");
      onClose();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível enviar a denúncia."));
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="denuncia-title">
      <span className="zoop-eyebrow">Denunciar</span>
      <h2 id="denuncia-title">O que há de errado com {alvo.conversaId ? "esta conversa" : alvo.comentarioId ? "este comentário" : "esta publicação"}?</h2>
      <form className="zoop-form-grid" onSubmit={enviar}>
        <label className="is-wide">
          <span>Motivo ({motivo.length}/{MAX_MOTIVO} caracteres)</span>
          <textarea value={motivo} onChange={(event) => setMotivo(event.target.value)} maxLength={MAX_MOTIVO} rows={3} placeholder="Ex.: propaganda, ofensa, dados pessoais de alguém" required />
        </label>
        <p className="zoop-booking-hint is-wide">{alvo.conversaId ? "Para analisar, a equipe Zoop vai ler as mensagens desta conversa. A outra pessoa não é avisada da denúncia." : "O autor não fica sabendo quem denunciou."}</p>
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={!motivo.trim()}>Enviar denúncia</button>
        </div>
      </form>
    </Modal>
  );
}

type Filtro = { tipo?: PostTipo; meus?: boolean; autorId?: number; q?: string; salvos?: boolean; seguindo?: boolean };

/**
 * Lista paginada de publicações com reações, comentários e denúncia.
 * Mude `versao` para recarregar; use `key` no componente para voltar à primeira página ao trocar de filtro.
 */
export function ListaDePosts({ filtro, versao = 0, vazio }: { filtro: Filtro; versao?: number; vazio: { title: string; description?: string } }) {
  const { user } = useAuth();
  const isAdmin = user?.role === "ROLE_ADMIN";
  const [pagina, setPagina] = useState(0);
  const [recargas, setRecargas] = useState(0);
  const [feed, setFeed] = useState<{ chave: string; dados: Pagina<ComunidadePost> } | null>(null);
  const [erroChave, setErroChave] = useState("");
  const [alvo, setAlvo] = useState<Alvo | null>(null);
  const { tipo, meus, autorId, q, salvos, seguindo } = filtro;
  const chave = `${tipo}:${meus}:${autorId}:${q}:${salvos}:${seguindo}:${pagina}:${versao}:${recargas}`;

  useEffect(() => {
    let cancelado = false;
    comunidadeService
      .listar({ tipo, meus: meus || undefined, autorId, q: q || undefined, salvos: salvos || undefined, seguindo: seguindo || undefined, page: pagina })
      .then((dados) => { if (!cancelado) setFeed({ chave, dados }); })
      .catch(() => { if (!cancelado) setErroChave(chave); });
    return () => {
      cancelado = true;
    };
  }, [tipo, meus, autorId, q, salvos, seguindo, pagina, chave]);

  function atualizar(post: ComunidadePost) {
    setFeed((atual) => atual && { ...atual, dados: { ...atual.dados, itens: atual.dados.itens.map((item) => (item.id === post.id ? post : item)) } });
  }

  const recarregar = () => setRecargas((atual) => atual + 1);
  const posts = feed?.chave === chave ? feed.dados : null;

  if (erroChave === chave) return <ErrorState message="Não foi possível carregar as publicações." onRetry={recarregar} />;
  if (!posts) return <LoadingState label="Carregando publicações..." />;
  if (posts.itens.length === 0) return <EmptyState title={vazio.title} description={vazio.description} icon={<MessagesSquare />} />;

  return (
    <>
      {posts.itens.map((post) => <PostCard post={post} isAdmin={isAdmin} onChange={atualizar} onRemovido={recarregar} onDenunciar={setAlvo} key={post.id} />)}
      {posts.totalPaginas > 1 && (
        <nav className="zoop-pagination" aria-label="Páginas de publicações">
          <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina - 1)} disabled={pagina === 0}>Mais recentes</button>
          <span>Página {pagina + 1} de {posts.totalPaginas}</span>
          <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina + 1)} disabled={pagina + 1 >= posts.totalPaginas}>Mais antigas</button>
        </nav>
      )}
      {alvo && <DenunciaModal alvo={alvo} onClose={() => setAlvo(null)} />}
    </>
  );
}
