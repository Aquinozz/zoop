"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { Camera, Crop, ExternalLink, ImagePlus, Plus, Save, Trash2, X } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { useAuth } from "@/lib/auth";
import { PhotoEditor } from "@/components/zoop/photo-editor";
import { ErrorState, LoadingState, PageIntro, PersonAvatar } from "@/components/zoop/ui";
import { agendamentoService, authService, prestadorService } from "@/lib/services";
import { isoDay } from "@/lib/agenda";
import { errorMessage, formatPrestadorType, initialsOf, splitServicos } from "@/lib/format";
import type { DiaSemana, HorarioDia, HorarioServico, PrecoServico, PrestadorResponseDto } from "@/lib/types";

type Form = {
  telefone: string;
  descricao: string;
  cidade: string;
  bairro: string;
};

const DIAS: { dia: DiaSemana; nome: string }[] = [
  { dia: "MONDAY", nome: "Segunda" },
  { dia: "TUESDAY", nome: "Terça" },
  { dia: "WEDNESDAY", nome: "Quarta" },
  { dia: "THURSDAY", nome: "Quinta" },
  { dia: "FRIDAY", nome: "Sexta" },
  { dia: "SATURDAY", nome: "Sábado" },
  { dia: "SUNDAY", nome: "Domingo" },
];
const MAX_DIAS_BLOQUEADOS = 60;

/** `abre2`/`fecha2` são o segundo período do dia (depois do intervalo); `intervalo` diz se ele está em uso. */
type Semana = Record<DiaSemana, { ativo: boolean; abre: string; fecha: string; intervalo: boolean; abre2: string; fecha2: string }>;

function toSemana(horarios?: HorarioDia[]): Semana {
  const semana = Object.fromEntries(DIAS.map(({ dia }) => [dia, { ativo: false, abre: "08:00", fecha: "18:00", intervalo: false, abre2: "14:00", fecha2: "18:00" }])) as Semana;
  // Os horários vêm em ordem: o primeiro de cada dia é o período principal e o segundo, o de depois do intervalo.
  for (const horario of horarios ?? []) {
    const linha = semana[horario.dia];
    semana[horario.dia] = linha.ativo
      ? { ...linha, intervalo: true, abre2: horario.abre, fecha2: horario.fecha }
      : { ...linha, ativo: true, abre: horario.abre, fecha: horario.fecha };
  }
  return semana;
}

/** Horário próprio de cada serviço, já no formato do editor da semana. */
function toProprios(horarios?: HorarioServico[]): Record<string, Semana> {
  const porServico: Record<string, HorarioDia[]> = {};
  for (const { servico, dia, abre, fecha } of horarios ?? []) (porServico[servico] ??= []).push({ dia, abre, fecha });
  return Object.fromEntries(Object.entries(porServico).map(([servico, lista]) => [servico, toSemana(lista)]));
}

/** Períodos da semana editada, no formato da API (o segundo período do dia é o de depois do intervalo). */
function periodosDe(semana: Semana): HorarioDia[] {
  return DIAS.filter(({ dia }) => semana[dia].ativo).flatMap(({ dia }) => {
    const linha = semana[dia];
    return linha.intervalo
      ? [{ dia, abre: linha.abre, fecha: linha.fecha }, { dia, abre: linha.abre2, fecha: linha.fecha2 }]
      : [{ dia, abre: linha.abre, fecha: linha.fecha }];
  });
}

/** Primeiro problema da semana editada (`de` diz de qual serviço), para avisar antes de salvar; vazio se está certa. */
function erroDaSemana(semana: Semana, de = ""): string {
  const nomeDe = (alvo: DiaSemana) => DIAS.find(({ dia }) => dia === alvo)?.nome.toLowerCase();
  const invalido = periodosDe(semana).find((horario) => !horario.abre || !horario.fecha || horario.abre >= horario.fecha);
  if (invalido) return `${de}Em ${nomeDe(invalido.dia)}, o horário de abertura deve ser antes do fechamento.`;
  const sobreposto = DIAS.find(({ dia }) => semana[dia].ativo && semana[dia].intervalo && semana[dia].abre2 < semana[dia].fecha);
  if (sobreposto) return `${de}Em ${sobreposto.nome.toLowerCase()}, o segundo período precisa começar depois do fim do primeiro.`;
  return "";
}

/**
 * Os sete dias com abertura, fechamento e intervalo. Serve para a semana de atendimento e para o horário próprio de
 * cada serviço (`rotulo` diferencia os campos para leitor de tela).
 */
function EditorDaSemana({ semana, onChange, rotulo = "" }: { semana: Semana; onChange: (semana: Semana) => void; rotulo?: string }) {
  return (
    <div className="zoop-semana">
      {DIAS.map(({ dia, nome }) => {
        const linha = semana[dia];
        const mudar = (campos: Partial<Semana[DiaSemana]>) => onChange({ ...semana, [dia]: { ...linha, ...campos } });
        return (
          <div className={linha.ativo ? "" : "is-fechado"} key={dia}>
            <label><input type="checkbox" checked={linha.ativo} onChange={(event) => mudar({ ativo: event.target.checked })} aria-label={`${rotulo}${nome}`} /> {nome}</label>
            {linha.ativo ? (
              <>
                <input type="time" step={1800} value={linha.abre} onChange={(event) => mudar({ abre: event.target.value })} aria-label={`${rotulo}${nome}: abre às`} required />
                <span>às</span>
                <input type="time" step={1800} value={linha.fecha} onChange={(event) => mudar({ fecha: event.target.value })} aria-label={`${rotulo}${nome}: fecha às`} required />
                {linha.intervalo ? (
                  <>
                    <span>e</span>
                    <input type="time" step={1800} value={linha.abre2} onChange={(event) => mudar({ abre2: event.target.value })} aria-label={`${rotulo}${nome}: volta às`} required />
                    <span>às</span>
                    <input type="time" step={1800} value={linha.fecha2} onChange={(event) => mudar({ fecha2: event.target.value })} aria-label={`${rotulo}${nome}: fecha de novo às`} required />
                    <button className="zoop-text-button" type="button" onClick={() => mudar({ intervalo: false })}>Remover intervalo</button>
                  </>
                ) : (
                  <button className="zoop-text-button" type="button" onClick={() => mudar({ intervalo: true })}>Adicionar intervalo</button>
                )}
              </>
            ) : <small>Não atende</small>}
          </div>
        );
      })}
    </div>
  );
}

/** "2026-10-12" → "12 de out. de 2026", sem passar por UTC (que mudaria o dia no fuso do Brasil). */
/** Preços como o profissional digita ("60", "60,5" ou "1.250,00"), por serviço. */
function toPrecos(precos?: PrecoServico[]): Record<string, string> {
  return Object.fromEntries((precos ?? []).map(({ servico, preco }) => [servico, preco.toFixed(2).replace(".", ",")]));
}

/** "1.250,50" e "60.5" viram número; vazio vira null ("A combinar"); texto inválido vira NaN. */
function lerPreco(texto: string): number | null {
  const limpo = texto.trim().replace(/^R\$\s*/i, "");
  if (!limpo) return null;
  return Number(limpo.includes(",") ? limpo.replace(/\./g, "").replace(",", ".") : limpo);
}

function formatarDia(iso: string) {
  const [ano, mes, dia] = iso.split("-").map(Number);
  return new Date(ano, mes - 1, dia).toLocaleDateString("pt-BR", { weekday: "short", day: "2-digit", month: "short", year: "numeric" });
}

function toForm(profile: PrestadorResponseDto): Form {
  return {
    telefone: profile.telefone ?? "",
    descricao: profile.descricao ?? "",
    cidade: profile.cidade ?? "",
    bairro: profile.bairro ?? "",
  };
}

export default function ProfessionalProfilePage() {
  const notice = useZoopNotice();
  const { setFotoUrl } = useAuth();
  const [profile, setProfile] = useState<PrestadorResponseDto | null>(null);
  const [status, setStatus] = useState<"loading" | "ready" | "error" | "no-profile">("loading");
  const [form, setForm] = useState<Form>({ telefone: "", descricao: "", cidade: "", bairro: "" });
  const [semana, setSemana] = useState<Semana>(() => toSemana());
  const [bloqueados, setBloqueados] = useState<string[]>([]);
  const [novaData, setNovaData] = useState("");
  const [avisoBloqueio, setAvisoBloqueio] = useState("");
  const [hoje] = useState(() => isoDay(new Date()));
  const [services, setServices] = useState<string[]>([]);
  const [newService, setNewService] = useState("");
  // Serviços com horário próprio (os outros seguem a semana de atendimento) e se atende serviços diferentes juntos.
  const [proprios, setProprios] = useState<Record<string, Semana>>({});
  const [juntos, setJuntos] = useState(false);
  // Horas de antecedência para o tutor cancelar ou remarcar um atendimento confirmado; 0 = sem prazo.
  const [prazo, setPrazo] = useState(0);
  const [precos, setPrecos] = useState<Record<string, string>>({});
  const [porHora, setPorHora] = useState<Record<string, boolean>>({});
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState("");
  const [uploading, setUploading] = useState<"foto" | "banner" | null>(null);
  const [editor, setEditor] = useState<{ kind: "foto" | "banner"; source: File | string } | null>(null);
  const photoInput = useRef<HTMLInputElement>(null);
  const bannerInput = useRef<HTMLInputElement>(null);

  const apply = useCallback((data: PrestadorResponseDto) => {
    setProfile(data);
    setForm(toForm(data));
    setSemana(toSemana(data.horarios));
    setBloqueados(data.diasBloqueados ?? []);
    setServices(splitServicos(data.servicos));
    setProprios(toProprios(data.horariosPorServico));
    setJuntos(Boolean(data.atendeServicosJuntos));
    setPrazo(data.antecedenciaCancelamentoHoras ?? 0);
    setPrecos(toPrecos(data.precos));
    setPorHora(Object.fromEntries((data.precos ?? []).map(({ servico, porHora }) => [servico, !!porHora])));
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

  // Horário próprio começa igual à semana de atendimento, para o profissional só ajustar; desligado, o serviço volta a
  // seguir a semana.
  function alternarProprio(service: string, ligado: boolean) {
    setProprios((atual) => {
      const novo = { ...atual };
      if (ligado) novo[service] = semana;
      else delete novo[service];
      return novo;
    });
  }

  // Tirar o serviço da lista leva junto o horário próprio e o preço dele.
  function removeService(service: string) {
    setServices((current) => current.filter((item) => item !== service));
    alternarProprio(service, false);
    setPrecos((atual) => {
      const novo = { ...atual };
      delete novo[service];
      return novo;
    });
  }

  // Bloquear uma data não cancela o que já está marcado nela: avisa para o profissional resolver na agenda.
  function bloquearData() {
    const data = novaData;
    setBloqueados((atual) => [...atual, data].sort());
    setNovaData("");
    agendamentoService.listar({ de: data, ate: data })
      .then((lista) => {
        const ativos = lista.filter((item) => item.status === "AGENDADO" || item.status === "CONFIRMADO").length;
        // Fica na tela (não em aviso temporário) para dar tempo de ler e agir.
        setAvisoBloqueio(ativos ? `Você tem ${ativos} ${ativos === 1 ? "atendimento marcado" : "atendimentos marcados"} em ${formatarDia(data)}. Eles continuam valendo: cancele ou remarque pela agenda.` : "");
      })
      .catch(() => undefined);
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
    const comHorarioProprio = Object.entries(proprios).filter(([service]) => services.includes(service));
    const semDia = comHorarioProprio.find(([, semanaDoServico]) => !periodosDe(semanaDoServico).length);
    if (semDia) {
      setFormError(`Marque pelo menos um dia para ${semDia[0]} ou desmarque o horário próprio dele.`);
      return;
    }
    const erro = erroDaSemana(semana) || comHorarioProprio.map(([service, semanaDoServico]) => erroDaSemana(semanaDoServico, `${service}: `)).find(Boolean);
    if (erro) {
      setFormError(erro);
      return;
    }
    const comPreco = services.map((servico) => ({ servico, preco: lerPreco(precos[servico] ?? ""), porHora: !!porHora[servico] }));
    const precoInvalido = comPreco.find(({ preco }) => preco !== null && !(preco > 0 && preco <= 99999.99));
    if (precoInvalido) {
      setFormError(`Preço de ${precoInvalido.servico}: use um valor maior que zero (ex.: 60 ou 60,50) ou deixe em branco para "A combinar".`);
      return;
    }
    const horarios = periodosDe(semana);
    const horariosPorServico = comHorarioProprio.flatMap(([servico, semanaDoServico]) => periodosDe(semanaDoServico).map((periodo) => ({ servico, ...periodo })));
    setSaving(true);
    try {
      const updated = await prestadorService.atualizarPerfil({
        telefone: form.telefone.trim(),
        descricao: form.descricao.trim(),
        cidade: form.cidade.trim(),
        bairro: form.bairro.trim(),
        horarios,
        horariosPorServico,
        atendeServicosJuntos: juntos,
        antecedenciaCancelamentoHoras: prazo,
        precos: comPreco.filter((item): item is Required<PrecoServico> => item.preco !== null),
        diasBloqueados: bloqueados,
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
            <label><span>Cidade</span><input value={form.cidade} onChange={(event) => update("cidade", event.target.value)} required /></label>
            <label><span>Bairro</span><input value={form.bairro} onChange={(event) => update("bairro", event.target.value)} required /></label>
            <label className="is-wide"><span>Sobre você</span><textarea value={form.descricao} onChange={(event) => update("descricao", event.target.value)} maxLength={1000} placeholder="Conte sua experiência, especialidades e diferenciais." /></label>
          </div>
          <p className="zoop-form-hint">Cidade e bairro são usados para calcular sua localização na busca &quot;perto de mim&quot;.</p>
        </section>

        <section className="zoop-panel">
          <div className="zoop-panel__heading"><h2>Horário de atendimento</h2></div>
          <p className="zoop-form-hint">
            Marque os dias em que você atende e o horário de cada um. Use &quot;Adicionar intervalo&quot; se você para no almoço. Os tutores só conseguem agendar dentro desses períodos, em horários de 30 em 30 minutos.
            {!profile.horarios?.length && (profile.horarioFuncionamento
              ? ` Enquanto nenhum dia estiver marcado, vale o horário informado antes ("${profile.horarioFuncionamento}") para todos os dias.`
              : " Enquanto nenhum dia estiver marcado, os tutores podem pedir qualquer dia, das 8h às 18h.")}
          </p>
          <EditorDaSemana semana={semana} onChange={setSemana} />

          <h3 className="zoop-semana__titulo">Dias sem atendimento</h3>
          <p className="zoop-form-hint">Folgas, feriados e férias: essas datas ficam indisponíveis no calendário dos tutores (até {MAX_DIAS_BLOQUEADOS} datas). Agendamentos já marcados nelas não são cancelados automaticamente.</p>
          <div className="zoop-service-chips">
            {bloqueados.map((data) => (
              <span key={data}>
                {formatarDia(data)}
                <button type="button" onClick={() => setBloqueados((atual) => atual.filter((item) => item !== data))} aria-label={`Liberar ${formatarDia(data)}`}><X /></button>
              </span>
            ))}
            {!bloqueados.length && <p className="zoop-form-hint">Nenhuma data bloqueada.</p>}
          </div>
          {avisoBloqueio && <p className="zoop-indisponivel" role="status">{avisoBloqueio} <Link href="/profissional/agenda">Abrir agenda</Link></p>}
          <div className="zoop-service-add">
            <input type="date" min={hoje} value={novaData} onChange={(event) => setNovaData(event.target.value)} aria-label="Data sem atendimento" />
            <button
              className="zoop-secondary-button"
              type="button"
              disabled={!novaData || novaData < hoje || bloqueados.includes(novaData) || bloqueados.length >= MAX_DIAS_BLOQUEADOS}
              onClick={bloquearData}
            >
              <Plus /> Bloquear data
            </button>
          </div>
        </section>

        <section className="zoop-panel">
          <div className="zoop-panel__heading"><h2>Serviços oferecidos</h2><span className="zoop-form-count">{services.length}</span></div>
          {services.length ? (
            <ul className="zoop-servico-precos">
              {services.map((service) => (
                <li key={service}>
                  <strong>{service}</strong>
                  <label>
                    <span>R$</span>
                    <input
                      value={precos[service] ?? ""}
                      onChange={(event) => setPrecos((atual) => ({ ...atual, [service]: event.target.value }))}
                      inputMode="decimal"
                      placeholder="A combinar"
                      aria-label={`Preço de ${service}`}
                    />
                  </label>
                  <select
                    value={porHora[service] ? "hora" : "fixo"}
                    onChange={(event) => setPorHora((atual) => ({ ...atual, [service]: event.target.value === "hora" }))}
                    aria-label={`Cobrança de ${service}`}
                  >
                    <option value="fixo">fixo</option>
                    <option value="hora">por hora</option>
                  </select>
                  <button type="button" onClick={() => removeService(service)} aria-label={`Remover ${service}`}><X /></button>
                </li>
              ))}
            </ul>
          ) : <p className="zoop-form-hint">Nenhum serviço adicionado.</p>}
          {services.length > 0 && <p className="zoop-form-hint">Deixe o preço em branco para mostrar “A combinar” aos tutores. “Por hora” aparece como R$/h.</p>}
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

        <section className="zoop-panel">
          <div className="zoop-panel__heading"><h2>Horário de cada serviço</h2></div>
          <label className="zoop-servicos-juntos">
            <input type="checkbox" checked={juntos} onChange={(event) => setJuntos(event.target.checked)} />
            <span>
              Atendo serviços diferentes no mesmo horário
              <small>Ex.: uma consulta e um banho e tosa às 10h, com equipes diferentes. O mesmo serviço nunca fica duas vezes no mesmo horário. Deixe desmarcado se você faz um atendimento por vez.</small>
            </span>
          </label>
          <label className="zoop-servicos-juntos zoop-servicos-prazo">
            <span>
              Prazo para o tutor cancelar ou remarcar
              <small>Depois do prazo, um atendimento já confirmado só muda se você cancelar ou propor outro horário; o tutor fala com você pelo chat. Pedidos ainda não confirmados podem ser cancelados a qualquer momento.</small>
            </span>
            <select value={prazo} onChange={(event) => setPrazo(Number(event.target.value))}>
              <option value={0}>Sem prazo</option>
              {[2, 6, 12, 24, 48].map((horas) => <option key={horas} value={horas}>Até {horas}h antes</option>)}
            </select>
          </label>
          <p className="zoop-form-hint">Todo serviço segue o horário de atendimento. Dê um horário próprio ao serviço que só acontece em alguns dias ou horários (ex.: banho e tosa só de manhã): os tutores só conseguem marcá-lo nesses períodos.</p>
          {services.map((service) => (
            <div className="zoop-servico-horario" key={service}>
              <label>
                <input type="checkbox" checked={Boolean(proprios[service])} onChange={(event) => alternarProprio(service, event.target.checked)} />
                <span><strong>{service}</strong>: horário próprio</span>
              </label>
              {proprios[service]
                ? <EditorDaSemana semana={proprios[service]} onChange={(semanaDoServico) => setProprios((atual) => ({ ...atual, [service]: semanaDoServico }))} rotulo={`${service}, `} />
                : <small>Segue o horário de atendimento.</small>}
            </div>
          ))}
          {!services.length && <p className="zoop-form-hint">Adicione os serviços acima para dar um horário a cada um.</p>}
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
