"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { Camera, ChevronLeft, MapPin, MessageCircle, PawPrint, Pencil, UserCheck, UserPlus } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { FotoPrivada, ListaDePosts, papelDe } from "@/components/zoop/comunidade";
import { PhotoEditor } from "@/components/zoop/photo-editor";
import { ErrorState, LoadingState, Modal, PersonAvatar, PetAvatar } from "@/components/zoop/ui";
import { useAuth } from "@/lib/auth";
import { errorMessage, initialsOf } from "@/lib/format";
import { chatService, comunidadeService, usuarioService } from "@/lib/services";
import type { ComunidadePerfil } from "@/lib/types";

type ComunidadePet = ComunidadePerfil["pets"][number];

const MAX_BIO = 500;
const MAX_CIDADE = 120;

function EditarPerfil({ perfil, onClose, onSalvo }: { perfil: ComunidadePerfil; onClose: () => void; onSalvo: (perfil: ComunidadePerfil) => void }) {
  const notice = useZoopNotice();
  const [bio, setBio] = useState(perfil.bio ?? "");
  const [cidade, setCidade] = useState(perfil.cidade ?? "");
  const [mostrarPets, setMostrarPets] = useState(perfil.mostrarPets);
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");

  async function salvar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSalvando(true);
    try {
      onSalvo(await comunidadeService.editarPerfil({ bio, cidade, mostrarPets }));
      notice("Perfil atualizado.");
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível salvar o perfil."));
      setSalvando(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="editar-perfil-title">
      <span className="zoop-eyebrow">Meu perfil</span>
      <h2 id="editar-perfil-title">Como você aparece na comunidade</h2>
      <form className="zoop-form-grid" onSubmit={salvar}>
        <label className="is-wide">
          <span>Sobre você ({bio.length}/{MAX_BIO} caracteres)</span>
          <textarea value={bio} onChange={(event) => setBio(event.target.value)} maxLength={MAX_BIO} rows={4} placeholder="Conte um pouco sobre você e seus pets" />
        </label>
        <label className="is-wide">
          <span>Cidade (opcional)</span>
          <input value={cidade} onChange={(event) => setCidade(event.target.value)} maxLength={MAX_CIDADE} placeholder="Ex.: Salvador" />
        </label>
        <label className="zoop-check-row is-wide"><input type="checkbox" checked={mostrarPets} onChange={(event) => setMostrarPets(event.target.checked)} /> Mostrar meus pets no perfil</label>
        <p className="zoop-booking-hint is-wide">Seu e-mail e seus agendamentos nunca aparecem para outros membros.</p>
        {erro && <p className="zoop-auth-error is-wide" role="alert">{erro}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={salvando}>{salvando ? "Salvando..." : "Salvar perfil"}</button>
        </div>
      </form>
    </Modal>
  );
}

/** Fotos das publicações em que o pet foi marcado. */
function GaleriaDoPet({ pet, meu, onClose }: { pet: ComunidadePet; meu: boolean; onClose: () => void }) {
  const [fotos, setFotos] = useState<string[] | null>(null);
  const [erro, setErro] = useState(false);

  useEffect(() => {
    comunidadeService.fotosDoPet(pet.id).then(setFotos).catch(() => setErro(true));
  }, [pet.id]);

  return (
    <Modal onClose={onClose} labelledBy="galeria-pet-title">
      <span className="zoop-eyebrow">{pet.especie}</span>
      <h2 id="galeria-pet-title">Fotos de {pet.nome}</h2>
      {erro ? (
        <ErrorState message="Não foi possível carregar as fotos." />
      ) : !fotos ? (
        <LoadingState label="Carregando fotos..." />
      ) : fotos.length === 0 ? (
        <p className="zoop-booking-hint">{meu ? `Publique na comunidade marcando ${pet.nome} para as fotos aparecerem aqui.` : `${pet.nome} ainda não apareceu em nenhuma publicação com foto.`}</p>
      ) : (
        <ul className="zoop-galeria">
          {fotos.map((arquivo, index) => <li key={arquivo}><FotoPrivada arquivo={arquivo} alt={`Foto ${index + 1} de ${pet.nome}`} /></li>)}
        </ul>
      )}
      <div className="zoop-modal-actions">
        <button className="zoop-secondary-button" type="button" onClick={onClose}>Fechar</button>
      </div>
    </Modal>
  );
}

export default function PerfilDaComunidade() {
  const notice = useZoopNotice();
  const { user, setFotoUrl } = useAuth();
  const router = useRouter();
  const { id } = useParams<{ id: string }>();
  const [resultado, setResultado] = useState<{ id: string; perfil: ComunidadePerfil | null } | null>(null);
  const [editando, setEditando] = useState(false);
  const [galeria, setGaleria] = useState<ComunidadePet | null>(null);
  const [fotoNova, setFotoNova] = useState<File | null>(null);
  const fotoInput = useRef<HTMLInputElement>(null);

  useEffect(() => {
    let cancelado = false;
    comunidadeService
      .perfil(id === "me" ? "me" : Number(id))
      .then((perfil) => { if (!cancelado) setResultado({ id, perfil }); })
      .catch(() => { if (!cancelado) setResultado({ id, perfil: null }); });
    return () => {
      cancelado = true;
    };
  }, [id]);

  if (resultado?.id !== id) return <div className="zoop-page zoop-comunidade"><LoadingState label="Carregando perfil..." /></div>;
  const perfil = resultado.perfil;
  if (!perfil) return <div className="zoop-page zoop-comunidade"><ErrorState message="Não foi possível carregar este perfil." /></div>;

  const { autor } = perfil;
  // Profissionais mantêm foto e apresentação no perfil profissional.
  const editavel = perfil.meu && !autor.tipo;
  const atualizar = (novo: ComunidadePerfil) => setResultado({ id, perfil: novo });

  async function alternarSeguir() {
    const seguir = !perfil!.seguindo;
    atualizar({ ...perfil!, seguindo: seguir, seguidores: perfil!.seguidores + (seguir ? 1 : -1) });
    try {
      await comunidadeService.seguir(autor.id, seguir);
    } catch (err) {
      atualizar(perfil!);
      notice(errorMessage(err, "Não foi possível atualizar."));
    }
  }

  async function enviarMensagem() {
    try {
      const conversa = await chatService.iniciar(autor.id);
      router.push(`/mensagens?c=${conversa.id}`);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível abrir a conversa."));
    }
  }

  // Profissionais só escrevem para tutores que já agendaram com eles; a equipe do Zoop não usa o chat.
  const podeEscrever = !perfil.meu && !autor.equipe && user?.role !== "ROLE_ADMIN" && !(user?.role === "ROLE_PROFISSIONAL" && !autor.tipo);

  function escolherFoto(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    if (!file.type.startsWith("image/")) {
      notice("Escolha um arquivo de imagem.");
      return;
    }
    setFotoNova(file);
  }

  async function salvarFoto(file: File) {
    try {
      const me = await usuarioService.uploadFoto(file);
      setFotoUrl(me.fotoUrl ?? null);
      atualizar({ ...perfil!, autor: { ...autor, fotoUrl: me.fotoUrl ?? null } });
      setFotoNova(null);
      notice("Foto de perfil atualizada.");
    } catch (err) {
      notice(errorMessage(err, "Não foi possível enviar a foto."));
      throw err;
    }
  }

  return (
    <div className="zoop-page zoop-comunidade zoop-stagger">
      <Link className="zoop-text-button zoop-perfil__voltar" href="/comunidade"><ChevronLeft /> Comunidade</Link>

      <section className="zoop-panel zoop-perfil zoop-reveal">
        <PersonAvatar initials={initialsOf(autor.nome)} name={autor.nome} tone={autor.tipo ? "teal" : autor.equipe ? "green" : "rose"} size="lg" photoUrl={autor.fotoUrl} />
        <div>
          <h1>{autor.nome}</h1>
          <p className="zoop-perfil__papel">{papelDe(autor)}{perfil.cidade && <> · <MapPin aria-hidden="true" /> {perfil.cidade}</>} · {perfil.seguidores} {perfil.seguidores === 1 ? "seguidor" : "seguidores"}</p>
          {perfil.bio ? <p className="zoop-perfil__bio">{perfil.bio}</p> : perfil.meu && <p className="zoop-perfil__bio is-vazio">Você ainda não escreveu uma apresentação.</p>}
          <div className="zoop-perfil__acoes">
            {editavel && <button className="zoop-secondary-button" type="button" onClick={() => setEditando(true)}><Pencil /> Editar perfil</button>}
            {editavel && <button className="zoop-secondary-button" type="button" onClick={() => fotoInput.current?.click()}><Camera /> {autor.fotoUrl ? "Trocar foto" : "Adicionar foto"}</button>}
            {perfil.meu && autor.tipo && <Link className="zoop-secondary-button" href="/profissional/servicos"><Pencil /> Editar perfil profissional</Link>}
            {!perfil.meu && (
              <button className={perfil.seguindo ? "zoop-secondary-button" : "zoop-primary-button"} type="button" aria-pressed={perfil.seguindo} onClick={alternarSeguir}>
                {perfil.seguindo ? <><UserCheck /> Seguindo</> : <><UserPlus /> Seguir</>}
              </button>
            )}
            {podeEscrever && <button className="zoop-secondary-button" type="button" onClick={enviarMensagem}><MessageCircle /> Enviar mensagem</button>}
            {!perfil.meu && autor.tipo && <Link className="zoop-secondary-button" href={`/profissionais/${autor.id}`}>Ver perfil profissional</Link>}
          </div>
        </div>
      </section>

      {!autor.tipo && !autor.equipe && (perfil.pets.length > 0 || perfil.meu) && (
        <section className="zoop-panel zoop-perfil-pets zoop-reveal">
          <div className="zoop-panel__heading">
            <h2>{perfil.meu ? "Meus pets" : `Pets de ${autor.nome}`}</h2>
            {perfil.meu && <Link href="/tutor/pets">Gerenciar pets e fotos</Link>}
          </div>
          {perfil.meu && !perfil.mostrarPets && <p className="zoop-booking-hint">Só você está vendo esta lista: seus pets estão ocultos para os outros membros.</p>}
          {perfil.pets.length > 0 ? (
            <ul>
              {perfil.pets.map((pet) => (
                <li key={pet.id}>
                  <button type="button" onClick={() => setGaleria(pet)} aria-label={`Ver fotos de ${pet.nome}`}>
                    <PetAvatar size="lg" name={pet.nome} photoUrl={pet.fotoUrl} />
                    <strong>{pet.nome}</strong>
                    <small>{pet.especie} · ver fotos</small>
                  </button>
                </li>
              ))}
            </ul>
          ) : (
            <p className="zoop-booking-hint"><PawPrint aria-hidden="true" /> Você ainda não cadastrou nenhum pet.</p>
          )}
        </section>
      )}

      <h2 className="zoop-perfil__titulo">Publicações</h2>
      <ListaDePosts
        key={autor.id}
        filtro={{ autorId: autor.id }}
        vazio={{ title: perfil.meu ? "Você ainda não publicou" : "Nenhuma publicação ainda", description: perfil.meu ? "Publique na comunidade e marque um pet para as fotos dele aparecerem aqui." : undefined }}
      />

      {galeria && <GaleriaDoPet pet={galeria} meu={perfil.meu} onClose={() => setGaleria(null)} />}
      {editando && <EditarPerfil perfil={perfil} onClose={() => setEditando(false)} onSalvo={(novo) => { atualizar(novo); setEditando(false); }} />}
      <input ref={fotoInput} className="sr-only" type="file" accept="image/*" onChange={escolherFoto} tabIndex={-1} aria-hidden="true" />
      {fotoNova && <PhotoEditor source={fotoNova} format="quadrado" eyebrow="Meu perfil" title="Foto de perfil" onCancel={() => setFotoNova(null)} onSave={salvarFoto} />}
    </div>
  );
}
