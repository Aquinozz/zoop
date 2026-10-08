"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Search, Users } from "lucide-react";

import { EmptyState, ErrorState, LoadingState, PageIntro, PersonAvatar, StatusPill } from "@/components/zoop/ui";
import { initialsOf } from "@/lib/format";
import { adminService } from "@/lib/services";
import type { AdminUsuario, Pagina } from "@/lib/types";

const papeis = { TUTOR: "Tutor(a)", PROFISSIONAL: "Profissional", ADMIN: "Administrador" } as const;
const tons = { TUTOR: "success", PROFISSIONAL: "info", ADMIN: "warning" } as const;

export default function AdminUsuariosPage() {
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
              <article key={usuario.id}>
                <PersonAvatar initials={initialsOf(usuario.nome)} name={usuario.nome} tone={usuario.papel === "PROFISSIONAL" ? "teal" : usuario.papel === "ADMIN" ? "green" : "rose"} size="sm" />
                <span><strong>{usuario.nome}</strong><small>{usuario.email}</small></span>
                <StatusPill tone={tons[usuario.papel] ?? "neutral"}>{papeis[usuario.papel] ?? usuario.papel}</StatusPill>
                {usuario.papel === "PROFISSIONAL" ? <Link className="zoop-text-button" href={`/profissionais/${usuario.id}`}>Ver perfil</Link> : usuario.papel === "TUTOR" ? <Link className="zoop-text-button" href={`/comunidade/perfil/${usuario.id}`}>Ver perfil</Link> : <span />}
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
    </div>
  );
}
