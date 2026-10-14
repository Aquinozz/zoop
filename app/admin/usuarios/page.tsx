"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { KeyRound, Search, Users } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { EmptyState, ErrorState, LoadingState, Modal, PageIntro, PersonAvatar, StatusPill } from "@/components/zoop/ui";
import { errorMessage, initialsOf } from "@/lib/format";
import { adminService } from "@/lib/services";
import type { AdminUsuario, Pagina } from "@/lib/types";

const papeis = { TUTOR: "Tutor(a)", PROFISSIONAL: "Profissional", ADMIN: "Administrador" } as const;
const tons = { TUTOR: "success", PROFISSIONAL: "info", ADMIN: "warning" } as const;

function RedefinirSenha({ usuario, onClose }: { usuario: AdminUsuario; onClose: () => void }) {
  const notice = useZoopNotice();
  const [senha, setSenha] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");

  async function salvar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErro("");
    setSalvando(true);
    try {
      await adminService.redefinirSenha(usuario.id, senha);
      notice(`Senha de ${usuario.nome} redefinida.`);
      onClose();
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível redefinir a senha."));
      setSalvando(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="redefinir-senha-title">
      <span className="zoop-eyebrow">Recuperação de senha</span>
      <h2 id="redefinir-senha-title">Nova senha para {usuario.nome}</h2>
      <form className="zoop-form-grid" onSubmit={salvar}>
        <label className="is-wide"><span>Nova senha (6 a 72 caracteres)</span><input type="text" value={senha} onChange={(event) => setSenha(event.target.value)} minLength={6} maxLength={72} autoComplete="off" required /></label>
        <p className="zoop-booking-hint is-wide">A senha atual de {usuario.email} deixa de valer. Repasse a nova por um canal seguro; a pessoa também é avisada dentro do site.</p>
        {erro && <p className="zoop-auth-error is-wide" role="alert">{erro}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={salvando}>{salvando ? "Salvando..." : "Redefinir senha"}</button>
        </div>
      </form>
    </Modal>
  );
}

export default function AdminUsuariosPage() {
  const notice = useZoopNotice();
  const [redefinindo, setRedefinindo] = useState<AdminUsuario | null>(null);
  const [texto, setTexto] = useState("");
  const [busca, setBusca] = useState("");
  const [pagina, setPagina] = useState(0);
  const [versao, setVersao] = useState(0);
  const [resultado, setResultado] = useState<{ chave: string; dados: Pagina<AdminUsuario> } | null>(null);
  const [erroChave, setErroChave] = useState("");
  const chave = `${busca}:${pagina}:${versao}`;

  useEffect(() => {
    let cancelado = false;
    adminService.usuarios({ q: busca || undefined, page: pagina })
      .then((dados) => { if (!cancelado) setResultado({ chave, dados }); })
      .catch(() => { if (!cancelado) setErroChave(chave); });
    return () => {
      cancelado = true;
    };
  }, [busca, pagina, chave]);

  const dados = resultado?.chave === chave ? resultado.dados : null;

  async function alternarAtivo(usuario: AdminUsuario) {
    try {
      await adminService.definirAtivo(usuario.id, !usuario.ativo);
      notice(usuario.ativo ? `Conta de ${usuario.nome} desativada: ela não entra mais no site.` : `Conta de ${usuario.nome} reativada.`);
      setVersao((atual) => atual + 1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível alterar a conta."));
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Usuários" description="Todas as contas da plataforma, em ordem alfabética." />

      <form className="zoop-admin-busca zoop-reveal" role="search" onSubmit={(event) => { event.preventDefault(); setBusca(texto.trim()); setPagina(0); }}>
        <label><Search aria-hidden="true" /><input value={texto} onChange={(event) => setTexto(event.target.value)} placeholder="Buscar por nome ou e-mail" aria-label="Buscar por nome ou e-mail" /></label>
        <button className="zoop-secondary-button" type="submit">Buscar</button>
      </form>

      {erroChave === chave ? (
        <ErrorState message="Não foi possível carregar os usuários." onRetry={() => setVersao((atual) => atual + 1)} />
      ) : !dados ? (
        <LoadingState label="Carregando usuários..." />
      ) : dados.itens.length === 0 ? (
        <EmptyState title="Nenhum usuário encontrado" description="Tente outro nome ou e-mail." icon={<Users />} />
      ) : (
        <>
          <section className="zoop-panel zoop-admin-lista zoop-reveal" aria-label={`${dados.total} usuários`}>
            {dados.itens.map((usuario) => (
              <article className="zoop-admin-lista--acoes" key={usuario.id}>
                <PersonAvatar initials={initialsOf(usuario.nome)} name={usuario.nome} tone={usuario.papel === "PROFISSIONAL" ? "teal" : usuario.papel === "ADMIN" ? "green" : "rose"} size="sm" />
                <span><strong>{usuario.nome}</strong><small>{usuario.email}</small></span>
                <div className="zoop-admin-lista__estado">
                  <StatusPill tone={tons[usuario.papel] ?? "neutral"}>{papeis[usuario.papel] ?? usuario.papel}</StatusPill>
                  {!usuario.ativo && <StatusPill tone="neutral">Conta desativada</StatusPill>}
                </div>
                <div className="zoop-admin-lista__acoes">
                  <button className="zoop-text-button" type="button" onClick={() => setRedefinindo(usuario)}><KeyRound /> Redefinir senha</button>
                  {usuario.papel !== "ADMIN" && <button className="zoop-text-button" type="button" onClick={() => alternarAtivo(usuario)}>{usuario.ativo ? "Desativar conta" : "Reativar conta"}</button>}
                  {usuario.papel === "PROFISSIONAL" ? <Link className="zoop-text-button" href={`/profissionais/${usuario.id}`}>Ver perfil</Link> : usuario.papel === "TUTOR" ? <Link className="zoop-text-button" href={`/comunidade/perfil/${usuario.id}`}>Ver perfil</Link> : null}
                </div>
              </article>
            ))}
          </section>
          {dados.totalPaginas > 1 && (
            <nav className="zoop-pagination" aria-label="Páginas de usuários">
              <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina - 1)} disabled={pagina === 0}>Anterior</button>
              <span>Página {pagina + 1} de {dados.totalPaginas} · {dados.total} usuários</span>
              <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina + 1)} disabled={pagina + 1 >= dados.totalPaginas}>Próxima</button>
            </nav>
          )}
        </>
      )}
      {redefinindo && <RedefinirSenha usuario={redefinindo} onClose={() => setRedefinindo(null)} />}
    </div>
  );
}
