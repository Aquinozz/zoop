"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { Camera, LogOut, Pencil, Search, ShieldCheck, Trash2, UserMinus, UserPlus } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { papelDe, perfilHref } from "@/components/zoop/comunidade";
import { ErrorState, LoadingState, Modal, PersonAvatar } from "@/components/zoop/ui";
import { errorMessage, initialsOf } from "@/lib/format";
import { reduzirImagem } from "@/lib/imagem";
import { comunidadeService, grupoService } from "@/lib/services";
import type { ChatConversa, ChatMembro, ComunidadeAutor } from "@/lib/types";

const MAX_NOME = 80;
const MAX_DESCRICAO = 500;
const MAX_FOTO_BYTES = 5 * 1024 * 1024;

export function GrupoAvatar({ grupo, size = "sm" }: { grupo: { nome: string; fotoUrl?: string | null }; size?: "sm" | "md" | "lg" }) {
  return <PersonAvatar initials={initialsOf(grupo.nome)} name={grupo.nome} tone="gold" size={size} photoUrl={grupo.fotoUrl} />;
}

/** Cria um grupo, ou edita o da `conversa` quando ela vem. */
export function GrupoForm({ conversa, onClose, onSalvo }: { conversa?: ChatConversa; onClose: () => void; onSalvo: (conversa: ChatConversa) => void }) {
  const [nome, setNome] = useState(conversa?.grupo?.nome ?? "");
  const [descricao, setDescricao] = useState(conversa?.grupo?.descricao ?? "");
  const [publico, setPublico] = useState(conversa?.grupo?.publico ?? true);
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");

  async function salvar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSalvando(true);
    setErro("");
    try {
      const dados = { nome: nome.trim(), descricao: descricao.trim(), publico };
      onSalvo(conversa ? await grupoService.editar(conversa.id, dados) : await grupoService.criar(dados));
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível salvar o grupo."));
      setSalvando(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="grupo-form-title">
      <span className="zoop-eyebrow">Grupos</span>
      <h2 id="grupo-form-title">{conversa ? "Editar grupo" : "Novo grupo"}</h2>
      <form className="zoop-form-grid" onSubmit={salvar}>
        <label className="is-wide">
          <span>Nome</span>
          <input value={nome} onChange={(event) => setNome(event.target.value)} maxLength={MAX_NOME} required placeholder="Ex.: Mães de goldens" />
        </label>
        <label className="is-wide">
          <span>Descrição (opcional, {descricao.length}/{MAX_DESCRICAO})</span>
          <textarea value={descricao} onChange={(event) => setDescricao(event.target.value)} maxLength={MAX_DESCRICAO} rows={3} placeholder="Sobre o que o grupo conversa" />
        </label>
        <label className="zoop-check-row is-wide"><input type="checkbox" checked={publico} onChange={(event) => setPublico(event.target.checked)} /> Grupo público</label>
        <p className="zoop-booking-hint is-wide">
          {publico ? "Aparece na busca de grupos e qualquer pessoa do Zoop pode entrar." : "Não aparece na busca: só entra quem um administrador adicionar."}
        </p>
        {erro && <p className="zoop-auth-error is-wide" role="alert">{erro}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={salvando || !nome.trim()}>{salvando ? "Salvando..." : conversa ? "Salvar" : "Criar grupo"}</button>
        </div>
      </form>
    </Modal>
  );
}

/** Busca pessoas pelo nome para adicionar ao grupo. */
function AdicionarPessoas({ grupoId, membros, onAdicionado }: { grupoId: number; membros: ChatMembro[]; onAdicionado: (membro: ChatMembro) => void }) {
  const notice = useZoopNotice();
  const [termo, setTermo] = useState("");
  const [resultados, setResultados] = useState<ComunidadeAutor[]>([]);

  useEffect(() => {
    if (termo.trim().length < 2) return;
    let cancelado = false;
    const timer = window.setTimeout(() => {
      comunidadeService.buscarPerfis(termo.trim()).then((pessoas) => { if (!cancelado) setResultados(pessoas); }).catch(() => undefined);
    }, 300);
    return () => {
      cancelado = true;
      window.clearTimeout(timer);
    };
  }, [termo]);

  const noGrupo = new Set(membros.map((membro) => membro.usuario.id));
  // Com menos de 2 letras a busca não roda; o resultado anterior some.
  const visiveis = termo.trim().length < 2 ? [] : resultados;

  async function adicionar(pessoa: ComunidadeAutor) {
    try {
      onAdicionado(await grupoService.adicionar(grupoId, pessoa.id));
      notice(`${pessoa.nome} entrou no grupo.`);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível adicionar."));
    }
  }

  return (
    <div className="zoop-grupo__adicionar">
      <label className="zoop-grupo__busca">
        <Search aria-hidden="true" />
        <span className="sr-only">Buscar pessoa pelo nome</span>
        <input value={termo} onChange={(event) => setTermo(event.target.value)} placeholder="Adicionar pessoa: digite o nome" />
      </label>
      {visiveis.length > 0 && (
        <ul className="zoop-grupo__membros">
          {visiveis.map((pessoa) => (
            <li key={pessoa.id}>
              <PersonAvatar initials={initialsOf(pessoa.nome)} name={pessoa.nome} tone={pessoa.tipo ? "teal" : "rose"} size="sm" photoUrl={pessoa.fotoUrl} />
              <span><strong>{pessoa.nome}</strong><small>{papelDe(pessoa)}</small></span>
              {noGrupo.has(pessoa.id)
                ? <small>Já está no grupo</small>
                : <button className="zoop-text-button" type="button" onClick={() => adicionar(pessoa)}><UserPlus /> Adicionar</button>}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** Informações e membros do grupo; administradores editam, adicionam, removem e excluem. */
export function GrupoDetalhes({ conversa, onClose, onMudou, onSaiu }: {
  conversa: ChatConversa;
  onClose: () => void;
  onMudou: () => void;
  onSaiu: () => void;
}) {
  const notice = useZoopNotice();
  const grupo = conversa.grupo!;
  const [membros, setMembros] = useState<ChatMembro[] | null>(null);
  const [erro, setErro] = useState(false);
  const [editando, setEditando] = useState(false);
  const [confirmando, setConfirmando] = useState<"sair" | "excluir" | null>(null);
  const fotoInput = useRef<HTMLInputElement>(null);

  function carregar() {
    grupoService.membros(conversa.id).then((lista) => { setMembros(lista); setErro(false); }).catch(() => setErro(true));
  }

  useEffect(carregar, [conversa.id]);

  const eu = membros?.find((membro) => membro.eu);

  async function agir(acao: () => Promise<unknown>, sucesso: string) {
    try {
      await acao();
      notice(sucesso);
      carregar();
      onMudou();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível concluir."));
    }
  }

  async function trocarFoto(event: React.ChangeEvent<HTMLInputElement>) {
    const original = event.target.files?.[0];
    event.target.value = "";
    if (!original) return;
    const file = await reduzirImagem(original);
    if (file.size > MAX_FOTO_BYTES) {
      notice("A foto pode ter até 5 MB.");
      return;
    }
    agir(() => grupoService.trocarFoto(conversa.id, file), "Foto do grupo atualizada.");
  }

  async function encerrar(tipo: "sair" | "excluir") {
    try {
      if (tipo === "sair") await grupoService.remover(conversa.id, eu!.usuario.id);
      else await grupoService.excluir(conversa.id);
      notice(tipo === "sair" ? "Você saiu do grupo." : "Grupo excluído.");
      onSaiu();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível concluir."));
    }
  }

  if (editando) {
    return <GrupoForm conversa={conversa} onClose={() => setEditando(false)} onSalvo={() => { setEditando(false); notice("Grupo atualizado."); onMudou(); }} />;
  }

  return (
    <Modal onClose={onClose} labelledBy="grupo-detalhes-title" className="zoop-grupo">
      <header className="zoop-grupo__topo">
        <GrupoAvatar grupo={grupo} size="lg" />
        <div>
          <span className="zoop-eyebrow">{grupo.publico ? "Grupo público" : "Grupo privado"} · {grupo.membros} {grupo.membros === 1 ? "membro" : "membros"}</span>
          <h2 id="grupo-detalhes-title">{grupo.nome}</h2>
          {grupo.descricao && <p>{grupo.descricao}</p>}
        </div>
      </header>

      {grupo.souAdmin && (
        <div className="zoop-perfil__acoes">
          <button className="zoop-secondary-button" type="button" onClick={() => setEditando(true)}><Pencil /> Editar</button>
          <button className="zoop-secondary-button" type="button" onClick={() => fotoInput.current?.click()}><Camera /> {grupo.fotoUrl ? "Trocar foto" : "Adicionar foto"}</button>
          <input ref={fotoInput} className="sr-only" type="file" accept="image/jpeg,image/png,image/webp" onChange={trocarFoto} tabIndex={-1} aria-hidden="true" />
        </div>
      )}

      <h3 className="zoop-grupo__titulo">Membros</h3>
      {grupo.souAdmin && membros && <AdicionarPessoas grupoId={conversa.id} membros={membros} onAdicionado={() => { carregar(); onMudou(); }} />}
      {erro ? (
        <ErrorState message="Não foi possível carregar os membros." onRetry={carregar} />
      ) : !membros ? (
        <LoadingState label="Carregando membros..." />
      ) : (
        <ul className="zoop-grupo__membros">
          {membros.map((membro) => (
            <li key={membro.usuario.id}>
              <PersonAvatar initials={initialsOf(membro.usuario.nome)} name={membro.usuario.nome} tone={membro.usuario.tipo ? "teal" : "rose"} size="sm" photoUrl={membro.usuario.fotoUrl} />
              <span>
                <Link href={perfilHref(membro.usuario)}><strong>{membro.eu ? "Você" : membro.usuario.nome}</strong></Link>
                <small>{membro.admin ? "Administrador" : papelDe(membro.usuario)}</small>
              </span>
              {grupo.souAdmin && !membro.eu && (
                <span className="zoop-grupo__acoes">
                  <button className="zoop-text-button" type="button" onClick={() => agir(() => grupoService.definirAdmin(conversa.id, membro.usuario.id, !membro.admin), membro.admin ? "Deixou de ser administrador." : "Agora é administrador.")}>
                    <ShieldCheck /> {membro.admin ? "Tirar admin" : "Tornar admin"}
                  </button>
                  <button className="zoop-text-button" type="button" onClick={() => agir(() => grupoService.remover(conversa.id, membro.usuario.id), `${membro.usuario.nome} foi removido.`)}>
                    <UserMinus /> Remover
                  </button>
                </span>
              )}
            </li>
          ))}
        </ul>
      )}

      {confirmando ? (
        <div className="zoop-modal-actions" role="alert">
          <p className="zoop-booking-hint">
            {confirmando === "sair"
              ? grupo.souAdmin && membros?.filter((membro) => membro.admin).length === 1 ? "Você é o único administrador: o membro mais antigo assume. Sair do grupo?" : "Sair do grupo?"
              : "Excluir o grupo apaga todas as mensagens e fotos para todos. Não dá para desfazer."}
          </p>
          <button className="zoop-secondary-button" type="button" onClick={() => setConfirmando(null)}>Voltar</button>
          <button className="zoop-danger-button" type="button" onClick={() => encerrar(confirmando)}>{confirmando === "sair" ? "Sair" : "Excluir grupo"}</button>
        </div>
      ) : (
        <div className="zoop-modal-actions">
          {grupo.souAdmin && <button className="zoop-text-button zoop-grupo__perigo" type="button" onClick={() => setConfirmando("excluir")}><Trash2 /> Excluir grupo</button>}
          {eu && <button className="zoop-secondary-button" type="button" onClick={() => setConfirmando("sair")}><LogOut /> Sair do grupo</button>}
        </div>
      )}
    </Modal>
  );
}
