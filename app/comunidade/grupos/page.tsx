"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ChevronLeft, Plus, Search, Users } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { GrupoAvatar, GrupoForm } from "@/components/zoop/grupos";
import { EmptyState, ErrorState, LoadingState, PageIntro } from "@/components/zoop/ui";
import { errorMessage } from "@/lib/format";
import { grupoService } from "@/lib/services";
import type { ChatGrupoResumo } from "@/lib/types";

/** Grupos públicos da comunidade: buscar, entrar e criar. */
export default function GruposPage() {
  const notice = useZoopNotice();
  const router = useRouter();
  const [texto, setTexto] = useState("");
  const [busca, setBusca] = useState("");
  const [versao, setVersao] = useState(0);
  // `grupos` nulo é erro; resultado de outra busca ou versão conta como carregando.
  const [resultado, setResultado] = useState<{ chave: string; grupos: ChatGrupoResumo[] | null } | null>(null);
  const [criando, setCriando] = useState(false);
  const chave = `${busca}:${versao}`;

  useEffect(() => {
    let cancelado = false;
    grupoService.buscar(busca || undefined)
      .then((lista) => { if (!cancelado) setResultado({ chave, grupos: lista }); })
      .catch(() => { if (!cancelado) setResultado({ chave, grupos: null }); });
    return () => {
      cancelado = true;
    };
  }, [busca, chave]);

  const grupos = resultado?.chave === chave ? resultado.grupos : undefined;

  async function entrar(grupo: ChatGrupoResumo) {
    try {
      if (!grupo.souMembro) await grupoService.entrar(grupo.id);
      router.push(`/mensagens?c=${grupo.id}`);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível entrar no grupo."));
    }
  }

  return (
    <div className="zoop-page zoop-comunidade zoop-stagger">
      <Link className="zoop-text-button zoop-perfil__voltar" href="/comunidade"><ChevronLeft /> Comunidade</Link>
      <PageIntro
        title="Grupos"
        description="Converse com quem tem os mesmos interesses: a raça do seu pet, o bairro, os cuidados de um filhote."
        action={<button className="zoop-primary-button" type="button" onClick={() => setCriando(true)}><Plus /> Criar grupo</button>}
      />

      <form className="zoop-admin-busca zoop-reveal" role="search" onSubmit={(event) => { event.preventDefault(); setBusca(texto.trim()); }}>
        <label><Search aria-hidden="true" /><input value={texto} onChange={(event) => setTexto(event.target.value)} placeholder="Buscar grupos pelo nome" aria-label="Buscar grupos pelo nome" /></label>
        <button className="zoop-secondary-button" type="submit">Buscar</button>
        {busca && <button className="zoop-text-button" type="button" onClick={() => { setBusca(""); setTexto(""); }}>Limpar</button>}
      </form>

      {grupos === null ? (
        <ErrorState message="Não foi possível carregar os grupos." onRetry={() => setVersao((atual) => atual + 1)} />
      ) : !grupos ? (
        <LoadingState label="Carregando grupos..." />
      ) : grupos.length === 0 ? (
        <EmptyState
          title={busca ? "Nenhum grupo encontrado" : "Nenhum grupo ainda"}
          description={busca ? "Tente outro nome, ou crie o grupo que você procura." : "Crie o primeiro grupo e chame quem tem os mesmos interesses."}
          icon={<Users />}
        />
      ) : (
        <ul className="zoop-grupos zoop-reveal">
          {grupos.map((grupo) => (
            <li className="zoop-panel" key={grupo.id}>
              <GrupoAvatar grupo={grupo} size="md" />
              <div>
                <strong>{grupo.nome}</strong>
                <small>{grupo.membros} {grupo.membros === 1 ? "membro" : "membros"}</small>
                {grupo.descricao && <p>{grupo.descricao}</p>}
              </div>
              <button className={grupo.souMembro ? "zoop-secondary-button" : "zoop-primary-button"} type="button" onClick={() => entrar(grupo)}>
                {grupo.souMembro ? "Abrir" : "Entrar"}
              </button>
            </li>
          ))}
        </ul>
      )}

      {criando && <GrupoForm onClose={() => setCriando(false)} onSalvo={(nova) => router.push(`/mensagens?c=${nova.id}`)} />}
    </div>
  );
}
