"use client";

import { Fragment, Suspense, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Ban, ChevronLeft, Flag, ImagePlus, MessageCircle, Send, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { DenunciaModal, FotoPrivada, papelDe, perfilHref } from "@/components/zoop/comunidade";
import { EmptyState, ErrorState, LoadingState, PageIntro, PersonAvatar } from "@/components/zoop/ui";
import { useAuth } from "@/lib/auth";
import { reduzirImagem } from "@/lib/imagem";
import { errorMessage, formatShortDate, formatTime, initialsOf, parseBackendDate, sameDay } from "@/lib/format";
import { chatService } from "@/lib/services";
import type { ChatConversa, ChatMensagem } from "@/lib/types";

const MAX_TEXTO = 2000;
const MAX_FOTO_BYTES = 5 * 1024 * 1024;
const INTERVALO_MENSAGENS = 4000;
const INTERVALO_CONVERSAS = 15000;

/** Junta mensagens novas às atuais sem repetir (a consulta periódica pode trazer a que acabou de ser enviada). */
function juntar(atuais: ChatMensagem[] | null, novas: ChatMensagem[]) {
  const ids = new Set((atuais ?? []).map((mensagem) => mensagem.id));
  return [...(atuais ?? []), ...novas.filter((mensagem) => !ids.has(mensagem.id))];
}

function Conversa({ conversa, onAtividade }: { conversa: ChatConversa; onAtividade: () => void }) {
  const notice = useZoopNotice();
  const [mensagens, setMensagens] = useState<ChatMensagem[] | null>(null);
  const [erro, setErro] = useState(false);
  const [texto, setTexto] = useState("");
  const [foto, setFoto] = useState<File | null>(null);
  const [enviando, setEnviando] = useState(false);
  const [denunciando, setDenunciando] = useState(false);
  const ultimoId = useRef<number | undefined>(undefined);
  const lista = useRef<HTMLDivElement>(null);

  function receber(novas: ChatMensagem[]) {
    setErro(false);
    setMensagens((atuais) => juntar(atuais, novas));
    if (novas.length === 0) return;
    ultimoId.current = Math.max(ultimoId.current ?? 0, novas[novas.length - 1].id);
    // O servidor marcou a conversa como lida; o selo do menu é atualizado.
    window.dispatchEvent(new Event("zoop:chat-lido"));
  }

  // Busca só o que chegou depois da última mensagem conhecida, enquanto a aba está visível.
  useEffect(() => {
    let cancelado = false;
    const buscar = () => {
      if (document.hidden) return;
      chatService.mensagens(conversa.id, ultimoId.current)
        .then((novas) => { if (!cancelado) receber(novas); })
        .catch(() => { if (!cancelado) setErro(true); });
    };
    buscar();
    const timer = window.setInterval(buscar, INTERVALO_MENSAGENS);
    return () => {
      cancelado = true;
      window.clearInterval(timer);
    };
  }, [conversa.id]);

  const total = mensagens?.length ?? 0;
  useEffect(() => {
    if (lista.current) lista.current.scrollTop = lista.current.scrollHeight;
  }, [total]);

  async function escolherFoto(event: React.ChangeEvent<HTMLInputElement>) {
    const original = event.target.files?.[0];
    event.target.value = "";
    if (!original) return;
    const file = await reduzirImagem(original);
    if (file.size > MAX_FOTO_BYTES) {
      notice("A foto pode ter até 5 MB.");
      return;
    }
    setFoto(file);
  }

  async function alternarBloqueio() {
    try {
      await chatService.definirBloqueio(conversa.id, !conversa.bloqueada);
      notice(conversa.bloqueada ? "Conversa desbloqueada." : "Conversa bloqueada.");
      onAtividade();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível alterar o bloqueio."));
    }
  }

  async function enviar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (enviando || (!texto.trim() && !foto)) return;
    setEnviando(true);
    try {
      receber([await chatService.enviar(conversa.id, texto.trim(), foto)]);
      setTexto("");
      setFoto(null);
      onAtividade();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível enviar a mensagem."));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section className="zoop-panel zoop-chat__conversa" aria-label={`Conversa com ${conversa.com.nome}`}>
      <header>
        <Link className="zoop-chat__voltar" href="/mensagens" aria-label="Voltar para as conversas"><ChevronLeft /></Link>
        <PersonAvatar initials={initialsOf(conversa.com.nome)} name={conversa.com.nome} tone={conversa.com.tipo ? "teal" : "rose"} size="sm" photoUrl={conversa.com.fotoUrl} />
        <span>
          <Link href={perfilHref(conversa.com)}><strong>{conversa.com.nome}</strong></Link>
          <small>{papelDe(conversa.com)}</small>
        </span>
        {(!conversa.bloqueada || conversa.bloqueadaPorMim) && (
          <button className="zoop-text-button zoop-chat__bloquear" type="button" onClick={alternarBloqueio}><Ban /> {conversa.bloqueada ? "Desbloquear" : "Bloquear"}</button>
        )}
        <button className="zoop-text-button zoop-chat__bloquear" type="button" onClick={() => setDenunciando(true)}><Flag /> Denunciar</button>
      </header>
      {denunciando && <DenunciaModal alvo={{ conversaId: conversa.id }} onClose={() => setDenunciando(false)} />}

      <div className="zoop-chat__mensagens" ref={lista} role="log" aria-live="polite">
        {mensagens === null ? (
          erro ? <ErrorState message="Não foi possível carregar a conversa." /> : <LoadingState label="Carregando conversa..." />
        ) : mensagens.length === 0 ? (
          <p className="zoop-chat__vazio">Nenhuma mensagem ainda. Escreva a primeira.</p>
        ) : mensagens.map((mensagem, index) => {
          const quando = parseBackendDate(mensagem.criadaEm);
          const novoDia = index === 0 || !sameDay(quando, parseBackendDate(mensagens[index - 1].criadaEm));
          return (
            <Fragment key={mensagem.id}>
              {novoDia && <p className="zoop-chat__dia">{sameDay(quando, new Date()) ? "Hoje" : formatShortDate(mensagem.criadaEm)}</p>}
              <div className={`zoop-chat__msg ${mensagem.minha ? "is-minha" : ""}`}>
                {mensagem.foto && <FotoPrivada arquivo={mensagem.foto} alt={`Foto enviada por ${mensagem.minha ? "você" : conversa.com.nome}`} carregar={chatService.midia} />}
                {mensagem.texto && <p>{mensagem.texto}</p>}
                <small>{formatTime(mensagem.criadaEm)}</small>
              </div>
            </Fragment>
          );
        })}
      </div>

      {conversa.bloqueada ? (
        <p className="zoop-chat__bloqueada" role="status">
          {conversa.bloqueadaPorMim ? "Você bloqueou esta conversa. Ninguém envia mensagens até você desbloquear." : "Esta conversa foi bloqueada e não aceita novas mensagens."}
        </p>
      ) : (
      <form onSubmit={enviar}>
        {foto && (
          <p className="zoop-chat__anexo">
            <ImagePlus aria-hidden="true" /> {foto.name}
            <button type="button" aria-label="Remover foto" onClick={() => setFoto(null)}><X /></button>
          </p>
        )}
        <div>
          <label className="zoop-chat__foto" title="Enviar uma foto (JPG, PNG ou WebP, até 5 MB)">
            <ImagePlus />
            <span className="sr-only">Enviar uma foto (JPG, PNG ou WebP, até 5 MB)</span>
            <input type="file" accept="image/jpeg,image/png,image/webp" onChange={escolherFoto} />
          </label>
          <textarea
            value={texto}
            onChange={(event) => setTexto(event.target.value)}
            onKeyDown={(event) => {
              if (event.key !== "Enter" || event.shiftKey) return;
              event.preventDefault();
              event.currentTarget.form?.requestSubmit();
            }}
            maxLength={MAX_TEXTO}
            rows={1}
            placeholder="Escreva uma mensagem"
            aria-label="Escreva uma mensagem"
            aria-describedby="chat-limites"
          />
          <button className="zoop-primary-button" type="submit" disabled={enviando || (!texto.trim() && !foto)} aria-label="Enviar mensagem"><Send /></button>
        </div>
        <small id="chat-limites">Enter envia, Shift+Enter quebra a linha. Até {MAX_TEXTO} caracteres e uma foto de até 5 MB (JPG, PNG ou WebP) por mensagem.</small>
      </form>
      )}
    </section>
  );
}

function Mensagens() {
  const { user } = useAuth();
  const ativaId = Number(useSearchParams().get("c")) || null;
  const [conversas, setConversas] = useState<ChatConversa[] | null>(null);
  const [erro, setErro] = useState(false);
  const [versao, setVersao] = useState(0);

  useEffect(() => {
    let cancelado = false;
    const buscar = () => {
      if (document.hidden) return;
      chatService.conversas()
        .then((dados) => { if (!cancelado) { setConversas(dados); setErro(false); } })
        .catch(() => { if (!cancelado) setErro(true); });
    };
    buscar();
    const timer = window.setInterval(buscar, INTERVALO_CONVERSAS);
    return () => {
      cancelado = true;
      window.clearInterval(timer);
    };
  }, [versao, ativaId]);

  const ativa = conversas?.find((conversa) => conversa.id === ativaId) ?? null;
  const isTutor = user?.role === "ROLE_TUTOR";

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Mensagens" description={isTutor ? "Converse com os profissionais para tirar dúvidas e combinar o atendimento." : "Responda às dúvidas dos tutores e combine os detalhes do atendimento."} />

      {conversas === null ? (
        erro ? <ErrorState message="Não foi possível carregar suas conversas." onRetry={() => setVersao((atual) => atual + 1)} /> : <LoadingState label="Carregando conversas..." />
      ) : conversas.length === 0 ? (
        <EmptyState
          title="Nenhuma conversa ainda"
          description={isTutor ? "Abra o perfil de um profissional e clique em \"Enviar mensagem\"." : "Quando um tutor escrever para você, a conversa aparece aqui."}
          icon={<MessageCircle />}
          action={isTutor ? <Link className="zoop-primary-button" href="/servicos">Encontrar profissionais</Link> : undefined}
        />
      ) : (
        <div className={`zoop-chat zoop-reveal ${ativa ? "has-ativa" : ""}`}>
          <nav className="zoop-panel zoop-chat__lista" aria-label="Conversas">
            {conversas.map((conversa) => (
              <Link className={conversa.id === ativaId ? "is-active" : ""} href={`/mensagens?c=${conversa.id}`} key={conversa.id}>
                <PersonAvatar initials={initialsOf(conversa.com.nome)} name={conversa.com.nome} tone={conversa.com.tipo ? "teal" : "rose"} size="sm" photoUrl={conversa.com.fotoUrl} />
                <span>
                  <strong>{conversa.com.nome}</strong>
                  <small>{conversa.previa || "Conversa iniciada"}</small>
                </span>
                {conversa.naoLidas > 0 && conversa.id !== ativaId && <b className="zoop-nav-badge" aria-label={`${conversa.naoLidas} não lidas`}>{conversa.naoLidas}</b>}
              </Link>
            ))}
          </nav>
          {ativa ? (
            <Conversa conversa={ativa} onAtividade={() => setVersao((atual) => atual + 1)} key={ativa.id} />
          ) : (
            <section className="zoop-panel zoop-chat__conversa zoop-chat__conversa--vazia">
              <EmptyState title="Escolha uma conversa" description="Selecione uma conversa na lista para ver as mensagens." icon={<MessageCircle />} />
            </section>
          )}
        </div>
      )}
    </div>
  );
}

export default function MensagensPage() {
  return (
    <Suspense fallback={<LoadingState />}>
      <Mensagens />
    </Suspense>
  );
}
