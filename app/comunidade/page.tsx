"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { Flag, ImagePlus, MessageCircle, Search, Send, Users, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { Autor, FotoPrivada, ListaDePosts, MAX_MOTIVO, MAX_TEXTO_POST, tiposDePost } from "@/components/zoop/comunidade";
import { EmptyState, ErrorState, LoadingState, PageIntro, StatusPill } from "@/components/zoop/ui";
import { useAuth } from "@/lib/auth";
import { errorMessage, formatShortDate, formatTime } from "@/lib/format";
import { reduzirImagem } from "@/lib/imagem";
import { comunidadeService, petService } from "@/lib/services";
import type { ComunidadeDenuncia, DecisaoModeracao, MensagemDenunciada, PetResponseDto, PostTipo } from "@/lib/types";

const MAX_FOTOS = 4;
const MAX_FOTO_BYTES = 5 * 1024 * 1024;
const MAX_TEXTO = MAX_TEXTO_POST;

type Aba = "Recentes" | "Dúvidas" | "Seguindo" | "Salvos" | "Minhas publicações" | "Denúncias";

const vazios: Record<Exclude<Aba, "Denúncias">, { title: string; description: string }> = {
  Recentes: { title: "A comunidade está começando", description: "Use o campo acima para fazer a primeira publicação." },
  "Dúvidas": { title: "Nenhuma dúvida por aqui", description: "Publique marcando o tipo \"Dúvida\" para pedir ajuda." },
  Seguindo: { title: "Nada de quem você segue", description: "Abra o perfil de um membro e clique em \"Seguir\" para ver as publicações dele aqui." },
  Salvos: { title: "Nenhuma publicação salva", description: "Use \"Salvar\" em uma publicação para guardá-la aqui." },
  "Minhas publicações": { title: "Você ainda não publicou", description: "Use o campo acima para fazer a primeira publicação." },
};

function Compositor({ onPublicado }: { onPublicado: () => void }) {
  const notice = useZoopNotice();
  const { user } = useAuth();
  const [pets, setPets] = useState<PetResponseDto[]>([]);
  const [texto, setTexto] = useState("");
  const [tipo, setTipo] = useState<PostTipo>("RELATO");
  const [petId, setPetId] = useState<number | "">("");
  const [fotos, setFotos] = useState<File[]>([]);
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");
  const previas = useMemo(() => fotos.map((foto) => URL.createObjectURL(foto)), [fotos]);

  useEffect(() => () => previas.forEach((url) => URL.revokeObjectURL(url)), [previas]);

  useEffect(() => {
    if (user?.role !== "ROLE_TUTOR") return;
    petService.listar().then(setPets).catch(() => undefined);
  }, [user?.role]);

  async function escolherFotos(event: React.ChangeEvent<HTMLInputElement>) {
    const originais = Array.from(event.target.files ?? []);
    event.target.value = "";
    const escolhidas = await Promise.all(originais.map((foto) => reduzirImagem(foto)));
    const novas = [...fotos, ...escolhidas.filter((foto) => foto.size <= MAX_FOTO_BYTES)];
    setErro(novas.length > MAX_FOTOS ? `Envie até ${MAX_FOTOS} fotos por publicação.` : novas.length < fotos.length + escolhidas.length ? "Cada foto pode ter até 5 MB." : "");
    setFotos(novas.slice(0, MAX_FOTOS));
  }

  async function publicar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErro("");
    if (!texto.trim()) {
      setErro("Escreva algo para publicar.");
      return;
    }
    setEnviando(true);
    try {
      await comunidadeService.publicar({ texto: texto.trim(), tipo, petId: petId || undefined, fotos });
      setTexto("");
      setFotos([]);
      setPetId("");
      setTipo("RELATO");
      notice("Publicação enviada.");
      onPublicado();
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível publicar."));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className="zoop-panel zoop-composer zoop-reveal" onSubmit={publicar}>
      <label>
        <span>Compartilhe com a comunidade</span>
        <textarea value={texto} onChange={(event) => setTexto(event.target.value)} maxLength={MAX_TEXTO} rows={3} placeholder="Uma conquista do seu pet, uma dúvida, uma dica..." aria-describedby="composer-limites" />
      </label>
      <p className="zoop-composer__limites" id="composer-limites">
        <span>Até {MAX_FOTOS} fotos por publicação (JPG, PNG ou WebP), com no máximo 5 MB cada.</span>
        <span>{texto.length}/{MAX_TEXTO} caracteres</span>
      </p>
      {previas.length > 0 && (
        <ul className="zoop-composer__fotos">
          {previas.map((url, index) => (
            <li key={url}>
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img src={url} alt={`Foto ${index + 1} da publicação`} />
              <button type="button" aria-label={`Remover foto ${index + 1}`} onClick={() => setFotos(fotos.filter((_, i) => i !== index))}><X /></button>
            </li>
          ))}
        </ul>
      )}
      {erro && <p className="zoop-auth-error" role="alert">{erro}</p>}
      <div className="zoop-composer__acoes">
        <label>
          <span>Tipo</span>
          <select value={tipo} onChange={(event) => setTipo(event.target.value as PostTipo)}>
            {(Object.keys(tiposDePost) as PostTipo[]).map((item) => <option key={item} value={item}>{tiposDePost[item]}</option>)}
          </select>
        </label>
        {pets.length > 0 && (
          <label>
            <span>Pet (opcional)</span>
            <select value={petId} onChange={(event) => setPetId(event.target.value ? Number(event.target.value) : "")}>
              <option value="">Nenhum</option>
              {pets.map((pet) => <option key={pet.id} value={pet.id}>{pet.nome}</option>)}
            </select>
          </label>
        )}
        <label className="zoop-secondary-button zoop-composer__anexo">
          <ImagePlus /> Fotos ({fotos.length}/{MAX_FOTOS})
          <input type="file" accept="image/jpeg,image/png,image/webp" multiple onChange={escolherFotos} disabled={fotos.length >= MAX_FOTOS} />
        </label>
        <button className="zoop-primary-button" type="submit" disabled={enviando}><Send /> {enviando ? "Publicando..." : "Publicar"}</button>
      </div>
    </form>
  );
}

/** Mensagens da conversa denunciada; só carregam quando o admin pede, e só enquanto a denúncia está pendente. */
function ConversaDenunciada({ denunciaId }: { denunciaId: number }) {
  const [mensagens, setMensagens] = useState<MensagemDenunciada[] | null>(null);
  const [erro, setErro] = useState(false);
  const carregarFoto = useCallback((arquivo: string) => comunidadeService.midiaDenunciada(denunciaId, arquivo), [denunciaId]);

  useEffect(() => {
    comunidadeService.mensagensDenunciadas(denunciaId).then(setMensagens).catch(() => setErro(true));
  }, [denunciaId]);

  if (erro) return <p className="zoop-auth-error" role="alert">Não foi possível carregar a conversa.</p>;
  if (!mensagens) return <LoadingState label="Carregando conversa..." />;
  if (!mensagens.length) return <p className="zoop-booking-hint">A conversa não tem mensagens.</p>;
  return (
    <ol className="zoop-denuncia__conversa">
      {mensagens.map((mensagem) => (
        <li key={mensagem.id}>
          <small><strong>{mensagem.autor}</strong> · {formatShortDate(mensagem.criadaEm)} {formatTime(mensagem.criadaEm)}</small>
          {mensagem.foto && <FotoPrivada arquivo={mensagem.foto} alt={`Foto enviada por ${mensagem.autor}`} carregar={carregarFoto} />}
          {mensagem.texto && <p>{mensagem.texto}</p>}
        </li>
      ))}
    </ol>
  );
}

function FilaDeDenuncias() {
  const notice = useZoopNotice();
  const [fila, setFila] = useState<ComunidadeDenuncia[] | null>(null);
  const [erro, setErro] = useState(false);
  const [motivos, setMotivos] = useState<Record<number, string>>({});
  const [versao, setVersao] = useState(0);
  const [abertas, setAbertas] = useState<number[]>([]);

  useEffect(() => {
    let cancelado = false;
    comunidadeService.denuncias()
      .then((dados) => { if (!cancelado) { setFila(dados); setErro(false); } })
      .catch(() => { if (!cancelado) setErro(true); });
    return () => {
      cancelado = true;
    };
  }, [versao]);

  async function decidir(denuncia: ComunidadeDenuncia, decisao: DecisaoModeracao) {
    const motivo = (motivos[denuncia.id] ?? "").trim();
    if (decisao !== "MANTER" && !motivo) {
      notice("Informe o motivo; ele é mostrado ao autor.");
      return;
    }
    try {
      await comunidadeService.decidir(denuncia.id, decisao, motivo || undefined);
      notice(decisao === "MANTER" ? (denuncia.conversaId ? "Denúncia arquivada." : "Conteúdo mantido.") : denuncia.conversaId ? "Conversa bloqueada." : decisao === "OCULTAR" ? "Conteúdo ocultado." : "Conteúdo removido.");
      setVersao((atual) => atual + 1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível registrar a decisão."));
    }
  }

  if (erro) return <ErrorState message="Não foi possível carregar as denúncias." onRetry={() => setVersao((atual) => atual + 1)} />;
  if (fila === null) return <LoadingState label="Carregando denúncias..." />;
  if (!fila.length) return <EmptyState title="Nenhuma denúncia pendente" description="Quando alguém denunciar um conteúdo, ele aparece aqui." icon={<Flag />} />;

  return (
    <>
      {fila.map((denuncia) => (
        <article className="zoop-panel zoop-post zoop-denuncia" key={denuncia.id}>
          <header>
            <Autor autor={denuncia.autor} quando={denuncia.criadaEm} />
            <StatusPill tone="warning">{denuncia.conversaId ? "Conversa" : denuncia.comentarioId ? "Comentário" : "Publicação"}</StatusPill>
          </header>
          {denuncia.conversaId ? (
            abertas.includes(denuncia.id)
              ? <ConversaDenunciada denunciaId={denuncia.id} />
              : <button className="zoop-secondary-button zoop-denuncia__ver" type="button" onClick={() => setAbertas([...abertas, denuncia.id])}><MessageCircle /> Ver conversa</button>
          ) : <p className="zoop-post__texto">{denuncia.texto}</p>}
          {denuncia.fotos.length > 0 && (
            <div className={`zoop-post__fotos zoop-post__fotos--${denuncia.fotos.length}`}>
              {denuncia.fotos.map((arquivo, index) => <FotoPrivada key={arquivo} arquivo={arquivo} alt={`Foto ${index + 1} do conteúdo denunciado`} />)}
            </div>
          )}
          <p className="zoop-post__moderacao"><strong>Denúncia de {denuncia.denunciante}:</strong> {denuncia.motivo}</p>
          <label>
            <span>Motivo da decisão (mostrado ao autor, até {MAX_MOTIVO} caracteres)</span>
            <input value={motivos[denuncia.id] ?? ""} onChange={(event) => setMotivos({ ...motivos, [denuncia.id]: event.target.value })} maxLength={MAX_MOTIVO} placeholder="Obrigatório para ocultar ou remover" />
          </label>
          <div className="zoop-denuncia__acoes">
            {denuncia.conversaId ? (
              <>
                <button className="zoop-secondary-button" type="button" onClick={() => decidir(denuncia, "MANTER")}>Arquivar denúncia</button>
                <button className="zoop-danger-button" type="button" onClick={() => decidir(denuncia, "REMOVER")}>Bloquear conversa</button>
              </>
            ) : (
              <>
                <button className="zoop-secondary-button" type="button" onClick={() => decidir(denuncia, "MANTER")}>Manter</button>
                <button className="zoop-secondary-button" type="button" onClick={() => decidir(denuncia, "OCULTAR")}>Ocultar</button>
                <button className="zoop-danger-button" type="button" onClick={() => decidir(denuncia, "REMOVER")}>Remover</button>
              </>
            )}
          </div>
        </article>
      ))}
    </>
  );
}

export default function ComunidadePage() {
  const { user } = useAuth();
  const [aba, setAba] = useState<Aba>("Recentes");
  const [versao, setVersao] = useState(0);
  const [texto, setTexto] = useState("");
  const [busca, setBusca] = useState("");
  const abas: Aba[] = ["Recentes", "Dúvidas", "Seguindo", "Salvos", "Minhas publicações", ...(user?.role === "ROLE_ADMIN" ? (["Denúncias"] as Aba[]) : [])];

  return (
    <div className="zoop-page zoop-comunidade zoop-stagger">
      <PageIntro
        title="Comunidade"
        accent="Zoop"
        description="Compartilhe conquistas, tire dúvidas e troque experiências com outros tutores e profissionais."
        action={user?.role !== "ROLE_ADMIN" && <Link className="zoop-secondary-button" href="/comunidade/grupos"><Users /> Grupos</Link>}
      />

      {aba !== "Denúncias" && !busca && <Compositor onPublicado={() => { setAba("Recentes"); setVersao((atual) => atual + 1); }} />}

      <form className="zoop-admin-busca zoop-reveal" role="search" onSubmit={(event) => { event.preventDefault(); setBusca(texto.trim()); }}>
        <label><Search aria-hidden="true" /><input value={texto} onChange={(event) => setTexto(event.target.value)} placeholder="Buscar nas publicações" aria-label="Buscar nas publicações" /></label>
        <button className="zoop-secondary-button" type="submit">Buscar</button>
        {busca && <button className="zoop-text-button" type="button" onClick={() => { setBusca(""); setTexto(""); }}>Limpar</button>}
      </form>

      {!busca && (
        <div className="zoop-tabs zoop-reveal" role="tablist" aria-label="Filtrar publicações">
          {abas.map((label) => <button type="button" role="tab" aria-selected={aba === label} className={aba === label ? "is-active" : ""} onClick={() => setAba(label)} key={label}>{label}</button>)}
        </div>
      )}

      {busca ? (
        <>
          <p className="zoop-comunidade__resultado" role="status">Resultados para &quot;{busca}&quot;</p>
          <ListaDePosts key={`busca:${busca}`} versao={versao} filtro={{ q: busca }} vazio={{ title: "Nenhuma publicação encontrada", description: "Tente outras palavras." }} />
        </>
      ) : aba === "Denúncias" ? (
        <FilaDeDenuncias />
      ) : (
        <ListaDePosts
          key={aba}
          versao={versao}
          filtro={{ tipo: aba === "Dúvidas" ? "DUVIDA" : undefined, meus: aba === "Minhas publicações", salvos: aba === "Salvos", seguindo: aba === "Seguindo" }}
          vazio={vazios[aba]}
        />
      )}
    </div>
  );
}
