"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { Camera, CalendarDays, Crop, HeartPulse, PawPrint, Pencil, Plus, Scale, Stethoscope, Tag, Trash2 } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { PhotoEditor } from "@/components/zoop/photo-editor";
import { useAuth } from "@/lib/auth";
import { EmptyState, ErrorState, IconBadge, LoadingState, Modal, PageIntro, PetAvatar, StatusPill, TiltCard } from "@/components/zoop/ui";
import { agendamentoService, petService } from "@/lib/services";
import { anos, errorMessage, formatDateTime, parseBackendDate, statusLabel, statusTone } from "@/lib/format";
import type { AgendamentoResponseDto, PetResponseDto, VacinaPet } from "@/lib/types";
import { FichaDoPet } from "@/components/zoop/ficha-pet";

const especies = ["Cachorro", "Gato", "Coelho", "Ave", "Roedor", "Outro"];
const emptyForm = { nome: "", especie: "Cachorro", raca: "", idade: "" };

export default function PetsPage() {
  const notice = useZoopNotice();
  const { tutorId } = useAuth();
  const [pets, setPets] = useState<PetResponseDto[] | null>(null);
  const [appointments, setAppointments] = useState<AgendamentoResponseDto[]>([]);
  const [error, setError] = useState(false);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [adding, setAdding] = useState(false);
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState(emptyForm);
  const [formError, setFormError] = useState("");
  const [photoFile, setPhotoFile] = useState<File | null>(null);
  const [photoPreview, setPhotoPreview] = useState<string | null>(null);
  // Editor aberto: "pet" edita a foto do pet selecionado; "novo" ajusta a foto do cadastro.
  const [editor, setEditor] = useState<{ target: "pet" | "novo"; source: File | string } | null>(null);
  const [uploading, setUploading] = useState(false);
  const [removing, setRemoving] = useState<PetResponseDto | null>(null);
  const [editing, setEditing] = useState<PetResponseDto | null>(null);
  const [removeBusy, setRemoveBusy] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const newPhotoInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!photoFile) return;
    const url = URL.createObjectURL(photoFile);
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setPhotoPreview(url);
    return () => URL.revokeObjectURL(url);
  }, [photoFile]);

  const load = useCallback(() => {
    petService.listar().then((data) => { setPets(data); setError(false); }).catch(() => setError(true));
    agendamentoService.listar().then(setAppointments).catch(() => setAppointments([]));
  }, []);

  useEffect(load, [load]);

  const selected = useMemo(
    () => pets?.find((pet) => pet.id === selectedId) ?? pets?.[0] ?? null,
    [pets, selectedId],
  );

  const history = useMemo(
    () => appointments
      .filter((item) => item.pet?.id === selected?.id)
      .sort((a, b) => parseBackendDate(b.dataHora).getTime() - parseBackendDate(a.dataHora).getTime()),
    [appointments, selected],
  );

  function closeAdd() {
    setAdding(false);
    setForm(emptyForm);
    setPhotoFile(null);
    setPhotoPreview(null);
    setFormError("");
  }

  async function removePhoto() {
    if (!selected) return;
    setUploading(true);
    try {
      await petService.removerFoto(selected.id);
      notice("Foto removida.");
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível remover a foto."));
    } finally {
      setUploading(false);
    }
  }

  async function savePet(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError("");
    if (!tutorId) {
      setFormError("Sua sessão expirou. Entre novamente para continuar.");
      return;
    }
    const idade = Number(form.idade);
    if (!form.nome.trim() || !form.raca.trim() || !Number.isInteger(idade) || idade < 0 || idade > 40) {
      setFormError("Preencha nome, raça e uma idade válida (em anos).");
      return;
    }
    setSaving(true);
    try {
      const created = await petService.cadastrar({
        nome: form.nome.trim(),
        especie: form.especie,
        raca: form.raca.trim(),
        idade,
        tutorId,
      });
      if (photoFile) {
        try {
          await petService.uploadFoto(created.id, photoFile);
        } catch {
          notice("Pet cadastrado, mas a foto não pôde ser enviada.");
        }
      }
      closeAdd();
      setSelectedId(created.id);
      notice(`${created.nome} foi cadastrado com sucesso.`);
      load();
    } catch (err) {
      setFormError(errorMessage(err, "Não foi possível cadastrar o pet."));
    } finally {
      setSaving(false);
    }
  }

  function handlePhotoSelected(event: React.ChangeEvent<HTMLInputElement>, target: "pet" | "novo") {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    if (!file.type.startsWith("image/")) {
      notice("Escolha um arquivo de imagem.");
      return;
    }
    setEditor({ target, source: file });
  }

  async function saveEditedPhoto(file: File) {
    if (editor?.target === "novo") {
      setPhotoFile(file);
      setEditor(null);
      return;
    }
    if (!selected) return;
    setUploading(true);
    try {
      await petService.uploadFoto(selected.id, file);
      setEditor(null);
      notice("Foto atualizada com sucesso.");
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível enviar a foto."));
      throw err;
    } finally {
      setUploading(false);
    }
  }

  async function confirmRemove() {
    if (!removing) return;
    setRemoveBusy(true);
    try {
      await petService.remover(removing.id);
      notice(`${removing.nome} foi removido.`);
      setRemoving(null);
      setSelectedId(null);
      load();
    } catch (err) {
      notice(errorMessage(err, "Não foi possível remover o pet. Verifique se ele não possui agendamentos."));
    } finally {
      setRemoveBusy(false);
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title="Meus pets"
        description="Cadastre seus companheiros e acompanhe os atendimentos de cada um."
        action={<button className="zoop-primary-button" type="button" onClick={() => setAdding(true)}><Plus /> Adicionar pet</button>}
      />

      <input ref={fileInputRef} className="sr-only" type="file" accept="image/*" onChange={(event) => handlePhotoSelected(event, "pet")} tabIndex={-1} aria-hidden="true" />
      <input ref={newPhotoInputRef} className="sr-only" type="file" accept="image/*" onChange={(event) => handlePhotoSelected(event, "novo")} tabIndex={-1} aria-hidden="true" />

      {error && <div className="zoop-panel"><ErrorState message="Não foi possível carregar seus pets." onRetry={load} /></div>}
      {!error && pets === null && <div className="zoop-panel"><LoadingState label="Carregando pets..." /></div>}
      {!error && pets?.length === 0 && (
        <div className="zoop-panel">
          <EmptyState
            title="Nenhum pet cadastrado"
            description="Adicione seu primeiro pet para poder agendar atendimentos."
            action={<button className="zoop-primary-button" type="button" onClick={() => setAdding(true)}><Plus /> Adicionar pet</button>}
          />
        </div>
      )}

      {selected && pets && (
        <>
          {pets.length > 1 && (
            <div className="zoop-pet-switcher zoop-reveal" role="tablist" aria-label="Escolher pet">
              {pets.map((pet) => (
                <button type="button" role="tab" aria-selected={pet.id === selected.id} className={pet.id === selected.id ? "is-active" : ""} onClick={() => setSelectedId(pet.id)} key={pet.id}>
                  <PetAvatar size="sm" name={pet.nome} photoUrl={pet.fotoUrl} />
                  <span><strong>{pet.nome}</strong><small>{pet.especie}</small></span>
                </button>
              ))}
            </div>
          )}

          <section className="zoop-pet-profile-grid zoop-pet-profile-grid--single">
            <TiltCard className="zoop-panel zoop-pet-profile zoop-reveal">
              <div className="zoop-pet-avatar-wrap">
                <PetAvatar size="hero" name={selected.nome} photoUrl={selected.fotoUrl} />
                <div className="zoop-pet-photo-actions">
                  {selected.fotoUrl && (
                    <button className="zoop-pet-photo-button" type="button" onClick={() => setEditor({ target: "pet", source: selected.fotoUrl! })} disabled={uploading}>
                      <Crop /> Editar foto
                    </button>
                  )}
                  <button className="zoop-pet-photo-button" type="button" onClick={() => fileInputRef.current?.click()} disabled={uploading}>
                    <Camera /> {uploading ? "Enviando..." : selected.fotoUrl ? "Trocar foto" : "Adicionar foto"}
                  </button>
                  {selected.fotoUrl && (
                    <button className="zoop-pet-photo-button" type="button" onClick={removePhoto} disabled={uploading} aria-label="Remover foto" title="Remover foto">
                      <Trash2 />
                    </button>
                  )}
                </div>
              </div>
              <div className="zoop-pet-profile__copy">
                <span className="zoop-eyebrow">Perfil do pet</span>
                <h2>{selected.nome}</h2>
                <p>{selected.raca} • {anos(selected.idade)}</p>
                <dl>
                  <div><dt><PawPrint /> Espécie</dt><dd>{selected.especie}</dd></div>
                  <div><dt><Tag /> Raça</dt><dd>{selected.raca}</dd></div>
                  <div><dt><Scale /> Idade</dt><dd>{anos(selected.idade)}</dd></div>
                  <div><dt><HeartPulse /> Atendimentos</dt><dd>{history.length}</dd></div>
                </dl>
                <FichaDoPet pet={selected} />
                {selected.pesoKg == null && !selected.alergias && !selected.medicacao && !selected.cuidados && !selected.vacinas?.length && (
                  <p className="zoop-ficha-pet__dica">Preencha peso, alergias, cuidados e vacinas em &quot;Editar dados&quot;: o profissional vê isso no agendamento.</p>
                )}
                <div className="zoop-pet-profile__actions">
                  <button className="zoop-secondary-button" type="button" onClick={() => setEditing(selected)}><Pencil /> Editar dados</button>
                  <button className="zoop-danger-button" type="button" onClick={() => setRemoving(selected)}><Trash2 /> Remover pet</button>
                </div>
              </div>
            </TiltCard>
          </section>

          <section className="zoop-panel zoop-reveal">
            <div className="zoop-panel__heading">
              <div><span className="zoop-eyebrow">Linha do tempo</span><h2>Atendimentos de {selected.nome}</h2></div>
              <Link className="zoop-text-button" href="/servicos">Agendar <Plus /></Link>
            </div>
            {history.length ? history.map((item) => (
              <div className="zoop-timeline-item" key={item.id}>
                <IconBadge>{item.status === "FINALIZADO" ? <Stethoscope /> : <CalendarDays />}</IconBadge>
                <div>
                  <h3>{item.servico || "Atendimento"} · {item.prestador.nomePrestador}</h3>
                  <p><CalendarDays /> {formatDateTime(item.dataHora)}</p>
                </div>
                <StatusPill tone={statusTone(item.status)}>{statusLabel(item.status)}</StatusPill>
              </div>
            )) : (
              <EmptyState title="Nenhum atendimento ainda" description={`Os atendimentos de ${selected.nome} aparecerão aqui.`} />
            )}
          </section>
        </>
      )}

      {adding && !editor && (
        <Modal onClose={closeAdd} labelledBy="add-pet-title">
          <span className="zoop-eyebrow">Novo companheiro</span>
          <h2 id="add-pet-title">Adicionar pet</h2>
          <form className="zoop-form-grid" onSubmit={savePet}>
            <label><span>Nome</span><input value={form.nome} onChange={(event) => setForm((current) => ({ ...current, nome: event.target.value }))} required /></label>
            <label><span>Espécie</span><select value={form.especie} onChange={(event) => setForm((current) => ({ ...current, especie: event.target.value }))}>{especies.map((especie) => <option key={especie} value={especie}>{especie}</option>)}</select></label>
            <label><span>Raça</span><input value={form.raca} onChange={(event) => setForm((current) => ({ ...current, raca: event.target.value }))} placeholder="Ex.: SRD, Poodle" required /></label>
            <label><span>Idade (anos)</span><input type="number" min={0} max={40} value={form.idade} onChange={(event) => setForm((current) => ({ ...current, idade: event.target.value }))} required /></label>
            <div className="is-wide zoop-new-pet-photo">
              <span>Foto (opcional)</span>
              <div>
                {photoPreview ? (
                  // eslint-disable-next-line @next/next/no-img-element
                  <img src={photoPreview} alt="Prévia da foto" />
                ) : (
                  <PetAvatar size="md" />
                )}
                <button className="zoop-secondary-button" type="button" onClick={() => newPhotoInputRef.current?.click()}><Camera /> {photoFile ? "Trocar foto" : "Escolher foto"}</button>
                {photoFile && <button className="zoop-text-button" type="button" onClick={() => setEditor({ target: "novo", source: photoFile })}><Crop /> Ajustar</button>}
                {photoFile && <button className="zoop-text-button" type="button" onClick={() => { setPhotoFile(null); setPhotoPreview(null); }}>Remover</button>}
              </div>
            </div>
            {formError && <p className="zoop-auth-error is-wide" role="alert">{formError}</p>}
            <button className="zoop-primary-button is-wide" type="submit" disabled={saving}>{saving ? "Salvando..." : "Salvar pet"}</button>
          </form>
        </Modal>
      )}

      {editor && (
        <PhotoEditor
          source={editor.source}
          title={editor.target === "novo" ? "Ajustar foto" : selected ? `Foto de ${selected.nome}` : "Editar foto"}
          saveLabel={editor.target === "novo" ? "Usar esta foto" : "Salvar foto"}
          onCancel={() => setEditor(null)}
          onSave={saveEditedPhoto}
        />
      )}

      {editing && tutorId && (
        <EditPetModal
          pet={editing}
          tutorId={tutorId}
          onClose={() => setEditing(null)}
          onSaved={(updated) => {
            setEditing(null);
            notice(`Dados de ${updated.nome} atualizados.`);
            load();
          }}
        />
      )}

      {removing && (
        <Modal onClose={() => !removeBusy && setRemoving(null)} labelledBy="remove-pet-title">
          <span className="zoop-eyebrow">Remover pet</span>
          <h2 id="remove-pet-title">Remover {removing.nome}?</h2>
          <p className="zoop-modal__lead">O perfil de {removing.nome} será apagado. Esta ação não pode ser desfeita.</p>
          <div className="zoop-modal-actions">
            <button className="zoop-secondary-button" type="button" onClick={() => setRemoving(null)} disabled={removeBusy}>Manter pet</button>
            <button className="zoop-danger-button" type="button" onClick={confirmRemove} disabled={removeBusy}><Trash2 /> {removeBusy ? "Removendo..." : "Remover"}</button>
          </div>
        </Modal>
      )}
    </div>
  );
}

function EditPetModal({
  pet,
  tutorId,
  onClose,
  onSaved,
}: {
  pet: PetResponseDto;
  tutorId: number;
  onClose: () => void;
  onSaved: (pet: PetResponseDto) => void;
}) {
  const [form, setForm] = useState({
    nome: pet.nome, especie: pet.especie, raca: pet.raca, idade: String(pet.idade),
    pesoKg: pet.pesoKg == null ? "" : String(pet.pesoKg), alergias: pet.alergias ?? "", medicacao: pet.medicacao ?? "", cuidados: pet.cuidados ?? "",
  });
  const [vacinas, setVacinas] = useState<VacinaPet[]>(pet.vacinas ?? []);
  const hoje = new Date().toLocaleDateString("sv-SE");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const options = especies.includes(pet.especie) ? especies : [pet.especie, ...especies];

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    const idade = Number(form.idade);
    if (!form.nome.trim() || !form.raca.trim() || !Number.isInteger(idade) || idade < 0 || idade > 40) {
      setError("Preencha nome, raça e uma idade válida (em anos).");
      return;
    }
    const pesoKg = form.pesoKg.trim() ? Number(form.pesoKg.replace(",", ".")) : null;
    if (pesoKg != null && !(pesoKg > 0 && pesoKg <= 150)) {
      setError("Informe o peso em kg, por exemplo 12,5.");
      return;
    }
    const preenchidas = vacinas.filter((vacina) => vacina.nome.trim() || vacina.data);
    if (preenchidas.some((vacina) => !vacina.nome.trim() || !vacina.data)) {
      setError("Cada vacina precisa do nome e da data.");
      return;
    }
    setSaving(true);
    try {
      onSaved(await petService.atualizar(pet.id, {
        nome: form.nome.trim(), especie: form.especie, raca: form.raca.trim(), idade, tutorId,
        pesoKg, alergias: form.alergias, medicacao: form.medicacao, cuidados: form.cuidados,
        vacinas: preenchidas.map((vacina) => ({ nome: vacina.nome.trim(), data: vacina.data })),
      }));
    } catch (err) {
      setError(errorMessage(err, "Não foi possível salvar os dados do pet."));
      setSaving(false);
    }
  }

  return (
    <Modal onClose={() => !saving && onClose()} labelledBy="edit-pet-title">
      <span className="zoop-eyebrow">Editar pet</span>
      <h2 id="edit-pet-title">Dados de {pet.nome}</h2>
      <form className="zoop-form-grid" onSubmit={submit}>
        <label><span>Nome</span><input value={form.nome} onChange={(event) => setForm((current) => ({ ...current, nome: event.target.value }))} required /></label>
        <label><span>Espécie</span><select value={form.especie} onChange={(event) => setForm((current) => ({ ...current, especie: event.target.value }))}>{options.map((especie) => <option key={especie} value={especie}>{especie}</option>)}</select></label>
        <label><span>Raça</span><input value={form.raca} onChange={(event) => setForm((current) => ({ ...current, raca: event.target.value }))} required /></label>
        <label><span>Idade (anos)</span><input type="number" min={0} max={40} value={form.idade} onChange={(event) => setForm((current) => ({ ...current, idade: event.target.value }))} required /></label>
        <h3 className="is-wide zoop-ficha-pet__titulo">Ficha para o profissional <small>opcional</small></h3>
        <label><span>Peso (kg)</span><input inputMode="decimal" placeholder="Ex.: 12,5" value={form.pesoKg} onChange={(event) => setForm((current) => ({ ...current, pesoKg: event.target.value }))} /></label>
        <label><span>Alergias</span><input maxLength={300} placeholder="Ex.: frango, dipirona" value={form.alergias} onChange={(event) => setForm((current) => ({ ...current, alergias: event.target.value }))} /></label>
        <label className="is-wide"><span>Medicação em uso</span><input maxLength={300} placeholder="Nome e dose, se houver" value={form.medicacao} onChange={(event) => setForm((current) => ({ ...current, medicacao: event.target.value }))} /></label>
        <label className="is-wide"><span>Temperamento e cuidados</span><textarea maxLength={500} rows={3} placeholder="Ex.: tem medo do secador, não gosta que mexam nas patas" value={form.cuidados} onChange={(event) => setForm((current) => ({ ...current, cuidados: event.target.value }))} /></label>
        <fieldset className="is-wide zoop-vacinas">
          <legend>Vacinas</legend>
          {vacinas.map((vacina, index) => (
            <div key={index}>
              <input aria-label="Nome da vacina" maxLength={120} placeholder="Ex.: V10, Antirrábica" value={vacina.nome} onChange={(event) => setVacinas((atual) => atual.map((item, i) => (i === index ? { ...item, nome: event.target.value } : item)))} />
              <input aria-label="Data da vacina" type="date" max={hoje} value={vacina.data} onChange={(event) => setVacinas((atual) => atual.map((item, i) => (i === index ? { ...item, data: event.target.value } : item)))} />
              <button className="zoop-text-button" type="button" aria-label="Remover vacina" onClick={() => setVacinas((atual) => atual.filter((_, i) => i !== index))}><Trash2 /></button>
            </div>
          ))}
          <button className="zoop-text-button" type="button" onClick={() => setVacinas((atual) => [...atual, { nome: "", data: "" }])}><Plus /> Adicionar vacina</button>
        </fieldset>
        {error && <p className="zoop-auth-error is-wide" role="alert">{error}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose} disabled={saving}>Cancelar</button>
          <button className="zoop-primary-button" type="submit" disabled={saving}>{saving ? "Salvando..." : "Salvar alterações"}</button>
        </div>
      </form>
    </Modal>
  );
}
