"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { Camera, Crop, ExternalLink, ImagePlus, Plus, Save, Trash2, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { useAuth } from "@/lib/auth";
import { PhotoEditor } from "@/components/zoop/photo-editor";
import { ErrorState, LoadingState, PageIntro, PersonAvatar } from "@/components/zoop/ui";
import { authService, prestadorService } from "@/lib/services";
import { errorMessage, formatPrestadorType, initialsOf, splitServicos } from "@/lib/format";
import type { PrestadorResponseDto } from "@/lib/types";

type Form = {
  telefone: string;
  descricao: string;
  cidade: string;
  bairro: string;
  horarioFuncionamento: string;
};

function toForm(profile: PrestadorResponseDto): Form {
  return {
    telefone: profile.telefone ?? "",
    descricao: profile.descricao ?? "",
    cidade: profile.cidade ?? "",
    bairro: profile.bairro ?? "",
    horarioFuncionamento: profile.horarioFuncionamento ?? "",
  };
}

export default function ProfessionalProfilePage() {
  const notice = useZoopNotice();
  const { setFotoUrl } = useAuth();
  const [profile, setProfile] = useState<PrestadorResponseDto | null>(null);
  const [status, setStatus] = useState<"loading" | "ready" | "error" | "no-profile">("loading");
  const [form, setForm] = useState<Form>({ telefone: "", descricao: "", cidade: "", bairro: "", horarioFuncionamento: "" });
  const [services, setServices] = useState<string[]>([]);
  const [newService, setNewService] = useState("");
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState("");
  const [uploading, setUploading] = useState<"foto" | "banner" | null>(null);
  const [editor, setEditor] = useState<{ kind: "foto" | "banner"; source: File | string } | null>(null);
  const photoInput = useRef<HTMLInputElement>(null);
  const bannerInput = useRef<HTMLInputElement>(null);

  const apply = useCallback((data: PrestadorResponseDto) => {
    setProfile(data);
    setForm(toForm(data));
    setServices(splitServicos(data.servicos));
  }, []);

  const load = useCallback(() => {
    authService
      .me()
      .then(async (me) => {
        if (!me.prestadorModelId) {
          setStatus("no-profile");
          return;
        }
        apply(await prestadorService.buscarPorId(me.id));
        setStatus("ready");
      })
      .catch(() => setStatus("error"));
  }, [apply]);

  useEffect(load, [load]);

  function update(field: keyof Form, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  function addService(event?: React.FormEvent) {
    event?.preventDefault();
    const value = newService.trim().replace(/,/g, " ");
    if (!value) return;
    if (services.some((item) => item.toLowerCase() === value.toLowerCase())) {
      setNewService("");
      return;
    }
    setServices((current) => [...current, value]);
    setNewService("");
  }

  async function save(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError("");
    if (!form.cidade.trim() || !form.bairro.trim()) {
      setFormError("Cidade e bairro são obrigatórios para aparecer nas buscas por proximidade.");
      return;
    }
    if (!services.length) {
      setFormError("Adicione pelo menos um serviço.");
      return;
    }
    setSaving(true);
    try {
      const updated = await prestadorService.atualizarPerfil({
        telefone: form.telefone.trim(),
        descricao: form.descricao.trim(),
        cidade: form.cidade.trim(),
        bairro: form.bairro.trim(),
        horarioFuncionamento: form.horarioFuncionamento.trim(),
        servicos: services.join(", "),
      });
      apply(updated);
      notice("Perfil atualizado com sucesso.");
    } catch (err) {
      setFormError(errorMessage(err, "Não foi possível salvar o perfil."));
    } finally {
      setSaving(false);
    }
  }

  // Toda imagem passa pelo editor antes do envio (nova ou a atual, para reenquadrar).
  function pick(kind: "foto" | "banner", event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    if (!file.type.startsWith("image/")) {
      notice("Escolha um arquivo de imagem.");
      return;
    }
    setEditor({ kind, source: file });
  }

  async function upload(file: File) {
    if (!editor) return;
    const { kind } = editor;
    setUploading(kind);
    try {
      const updated = kind === "foto" ? await prestadorService.uploadFoto(file) : await prestadorService.uploadBanner(file);
      setProfile(updated);
      if (kind === "foto") setFotoUrl(updated.fotoUrl ?? null);
      setEditor(null);
      notice(kind === "foto" ? "Foto de perfil atualizada." : "Banner atualizado.");
    } catch (err) {
      notice(errorMessage(err, "Não foi possível enviar a imagem."));
      throw err;
    } finally {
      setUploading(null);
    }
  }

  async function removeBanner() {
    setUploading("banner");
    try {
      setProfile(await prestadorService.removerBanner());
      notice("Banner removido.");
    } catch (err) {
      notice(errorMessage(err, "Não foi possível remover o banner."));
    } finally {
      setUploading(null);
    }
  }

  if (status === "loading") return <div className="zoop-page"><div className="zoop-panel"><LoadingState label="Carregando perfil..." /></div></div>;
  if (status === "error") return <div className="zoop-page"><div className="zoop-panel"><ErrorState message="Não foi possível carregar seu perfil." onRetry={() => { setStatus("loading"); load(); }} /></div></div>;
  if (status === "no-profile" || !profile) {
    return (
      <div className="zoop-page">
        <PageIntro title="Perfil e serviços" description="Esta conta não possui um perfil de profissional vinculado." />
      </div>
    );
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro
        title="Perfil e"
        accent="serviços"
        description="Mantenha suas informações atualizadas: é isso que os tutores veem ao buscar e agendar."
        action={<Link className="zoop-secondary-button" href={`/profissionais/${profile.id}`} target="_blank"><ExternalLink /> Ver perfil público</Link>}
      />

      <input ref={photoInput} className="sr-only" type="file" accept="image/*" onChange={(event) => pick("foto", event)} tabIndex={-1} aria-hidden="true" />
      <input ref={bannerInput} className="sr-only" type="file" accept="image/*" onChange={(event) => pick("banner", event)} tabIndex={-1} aria-hidden="true" />

      <section className="zoop-panel zoop-profile-media zoop-reveal">
        <div className="zoop-profile-media__banner">
          {profile.bannerUrl ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={profile.bannerUrl} alt="Banner do perfil" />
          ) : (
            <span>Sem banner</span>
          )}
          <div className="zoop-profile-media__banner-actions">
            {profile.bannerUrl && (
              <button className="zoop-secondary-button" type="button" onClick={() => setEditor({ kind: "banner", source: profile.bannerUrl! })} disabled={uploading !== null}><Crop /> Ajustar</button>
            )}
            <button className="zoop-secondary-button" type="button" onClick={() => bannerInput.current?.click()} disabled={uploading !== null}>
              <ImagePlus /> {uploading === "banner" ? "Enviando..." : profile.bannerUrl ? "Trocar banner" : "Adicionar banner"}
            </button>
            {profile.bannerUrl && (
              <button className="zoop-danger-button" type="button" onClick={removeBanner} disabled={uploading !== null}><Trash2 /> Remover</button>
            )}
          </div>
        </div>
        <div className="zoop-profile-media__identity">
          <div className="zoop-profile-media__avatar">
            <PersonAvatar initials={initialsOf(profile.nomePrestador)} name={profile.nomePrestador} tone="teal" size="lg" photoUrl={profile.fotoUrl} />
            <button type="button" onClick={() => photoInput.current?.click()} disabled={uploading !== null} aria-label="Trocar foto de perfil"><Camera /></button>
          </div>
          <div>
            <h2>{profile.nomePrestador}</h2>
            <p>{formatPrestadorType(profile.type)} · {profile.email}</p>
            <div className="zoop-profile-media__photo-actions">
              {profile.fotoUrl && <button className="zoop-text-button" type="button" onClick={() => setEditor({ kind: "foto", source: profile.fotoUrl! })} disabled={uploading !== null}><Crop /> Ajustar foto</button>}
              <button className="zoop-text-button" type="button" onClick={() => photoInput.current?.click()} disabled={uploading !== null}><Camera /> {profile.fotoUrl ? "Trocar foto" : "Adicionar foto"}</button>
            </div>
          </div>
        </div>
      </section>

      {editor && (
        <PhotoEditor
          source={editor.source}
          format={editor.kind === "foto" ? "quadrado" : "banner"}
          eyebrow="Perfil profissional"
          title={editor.kind === "foto" ? "Foto de perfil" : "Banner do perfil"}
          saveLabel={editor.kind === "foto" ? "Salvar foto" : "Salvar banner"}
          onCancel={() => setEditor(null)}
          onSave={upload}
        />
      )}

      <form className="zoop-profile-form zoop-reveal" onSubmit={save}>
        <section className="zoop-panel">
          <div className="zoop-panel__heading"><h2>Informações</h2></div>
          <div className="zoop-form-grid">
            <label><span>Telefone</span><input value={form.telefone} onChange={(event) => update("telefone", event.target.value)} placeholder="(71) 99999-0000" inputMode="tel" /></label>
            <label><span>Horário de funcionamento</span><input value={form.horarioFuncionamento} onChange={(event) => update("horarioFuncionamento", event.target.value)} placeholder="Seg a Sex, 08:00 - 18:00" /></label>
            <label><span>Cidade</span><input value={form.cidade} onChange={(event) => update("cidade", event.target.value)} required /></label>
            <label><span>Bairro</span><input value={form.bairro} onChange={(event) => update("bairro", event.target.value)} required /></label>
            <label className="is-wide"><span>Sobre você</span><textarea value={form.descricao} onChange={(event) => update("descricao", event.target.value)} maxLength={1000} placeholder="Conte sua experiência, especialidades e diferenciais." /></label>
          </div>
          <p className="zoop-form-hint">O horário no formato &quot;08:00 - 18:00&quot; define os horários oferecidos aos tutores no agendamento. Cidade e bairro são usados para calcular sua localização na busca &quot;perto de mim&quot;.</p>
        </section>

        <section className="zoop-panel">
          <div className="zoop-panel__heading"><h2>Serviços oferecidos</h2><span className="zoop-form-count">{services.length}</span></div>
          <div className="zoop-service-chips">
            {services.map((service) => (
              <span key={service}>
                {service}
                <button type="button" onClick={() => setServices((current) => current.filter((item) => item !== service))} aria-label={`Remover ${service}`}><X /></button>
              </span>
            ))}
            {!services.length && <p className="zoop-form-hint">Nenhum serviço adicionado.</p>}
          </div>
          <div className="zoop-service-add">
            <input
              value={newService}
              onChange={(event) => setNewService(event.target.value)}
              onKeyDown={(event) => { if (event.key === "Enter") addService(event); }}
              placeholder="Ex.: Consulta, Vacinação, Banho"
              aria-label="Novo serviço"
            />
            <button className="zoop-secondary-button" type="button" onClick={() => addService()}><Plus /> Adicionar</button>
          </div>
        </section>

        {formError && <p className="zoop-auth-error" role="alert">{formError}</p>}
        <div className="zoop-save-row">
          <button className="zoop-secondary-button" type="button" onClick={() => apply(profile)} disabled={saving}>Descartar alterações</button>
          <button className="zoop-primary-button" type="submit" disabled={saving}><Save /> {saving ? "Salvando..." : "Salvar perfil"}</button>
        </div>
      </form>
    </div>
  );
}
