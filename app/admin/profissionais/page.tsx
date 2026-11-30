"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Plus, Search, Star, Stethoscope } from "lucide-react";

import { useZoopNotice } from "@/components/zoop/app-shell";
import { EmptyState, ErrorState, LoadingState, Modal, PageIntro, PersonAvatar, StatusPill } from "@/components/zoop/ui";
import { errorMessage, formatPrestadorType, formatRating, initialsOf, placeOf, prestadorTypeLabels } from "@/lib/format";
import { adminService } from "@/lib/services";
import type { AssinaturaStatus, EditarProfissionalDto, NovoPrestadorDto, Pagina, PrestadorResponseDto, TipoPrestador, VerificacaoProfissional } from "@/lib/types";

const assinaturas: Record<AssinaturaStatus, { rotulo: string; tom: "success" | "warning" | "info" | "neutral" }> = {
  ISENTO: { rotulo: "Isento", tom: "neutral" },
  PENDENTE: { rotulo: "Sem assinatura", tom: "warning" },
  EM_TESTE: { rotulo: "Em teste", tom: "info" },
  ATIVA: { rotulo: "Mensalidade em dia", tom: "success" },
  ATRASADA: { rotulo: "Pagamento pendente", tom: "warning" },
  CANCELADA: { rotulo: "Cancelada", tom: "neutral" },
};

/** Busca pública de profissionais do CFMV, onde a equipe confere o CRMV. */
const BUSCA_CFMV = "https://siscad.cfmv.gov.br/paginas/busca";

function formatarDocumento(documento: string) {
  return documento.length === 14
    ? documento.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, "$1.$2.$3/$4-$5")
    : documento.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, "$1.$2.$3-$4");
}

/** O que o profissional informou no cadastro e o resultado da consulta do CNPJ. */
function DadosDaVerificacao({ verificacao }: { verificacao: VerificacaoProfissional }) {
  if (!verificacao.documento && !verificacao.crmv) return null;
  const cnpj = verificacao.documento?.length === 14;
  return (
    <small className="zoop-admin-verificacao">
      {verificacao.documento && <span>{cnpj ? "CNPJ" : "CPF"} {formatarDocumento(verificacao.documento)}</span>}
      {cnpj && <span>{verificacao.cnpjSituacao ? `Receita: ${verificacao.cnpjSituacao}${verificacao.cnpjRazaoSocial ? ` · ${verificacao.cnpjRazaoSocial}` : ""}${verificacao.cnpjCnae ? ` · CNAE ${verificacao.cnpjCnae}` : ""}` : "CNPJ não consultado na Receita"}</span>}
      {verificacao.crmv && <span>CRMV {verificacao.crmv}-{verificacao.crmvUf} · <a href={BUSCA_CFMV} target="_blank" rel="noreferrer">conferir no CFMV</a></span>}
      {verificacao.recusadaEm && <span>Selo recusado: {verificacao.motivo}</span>}
    </small>
  );
}

function RecusarSelo({ profissional, onClose, onRecusado }: { profissional: PrestadorResponseDto; onClose: () => void; onRecusado: () => void }) {
  const [motivo, setMotivo] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");

  async function recusar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErro("");
    setSalvando(true);
    try {
      await adminService.recusarVerificacao(profissional.id, motivo.trim());
      onRecusado();
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível recusar o selo."));
      setSalvando(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="recusar-selo-title">
      <span className="zoop-eyebrow">Recusar selo</span>
      <h2 id="recusar-selo-title">{profissional.nomePrestador}</h2>
      <form className="zoop-form-grid" onSubmit={recusar}>
        <label className="is-wide"><span>Motivo, enviado ao profissional</span><textarea value={motivo} onChange={(event) => setMotivo(event.target.value)} maxLength={300} rows={3} placeholder="Ex.: não encontramos o CRMV informado no CFMV." required /></label>
        <p className="zoop-booking-hint is-wide">O profissional continua na busca e recebendo agendamentos, só não ganha o selo de verificado.</p>
        {erro && <p className="zoop-auth-error is-wide" role="alert">{erro}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={salvando || !motivo.trim()}>{salvando ? "Recusando..." : "Recusar selo"}</button>
        </div>
      </form>
    </Modal>
  );
}

const vazio: NovoPrestadorDto = { type: "VETERINARIO", nomePrestador: "", email: "", senha: "", telefone: "", servicos: "", descricao: "", cidade: "", bairro: "" };

function NovoProfissional({ onClose, onCriado }: { onClose: () => void; onCriado: (profissional: PrestadorResponseDto) => void }) {
  const [form, setForm] = useState<NovoPrestadorDto>(vazio);
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");
  const mudar = (campo: keyof NovoPrestadorDto, valor: string) => setForm((atual) => ({ ...atual, [campo]: valor }));

  async function salvar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErro("");
    setSalvando(true);
    try {
      onCriado(await adminService.criarProfissional({ ...form, nomePrestador: form.nomePrestador.trim(), email: form.email.trim(), descricao: form.descricao?.trim() || undefined }));
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível cadastrar o profissional."));
      setSalvando(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="novo-profissional-title">
      <span className="zoop-eyebrow">Novo profissional</span>
      <h2 id="novo-profissional-title">Cadastrar na rede Zoop</h2>
      <form className="zoop-form-grid" onSubmit={salvar}>
        <label className="is-wide"><span>Nome do profissional ou do estabelecimento</span><input value={form.nomePrestador} onChange={(event) => mudar("nomePrestador", event.target.value)} maxLength={120} required /></label>
        <label><span>Tipo</span><select value={form.type} onChange={(event) => mudar("type", event.target.value)}>{(Object.keys(prestadorTypeLabels) as TipoPrestador[]).map((tipo) => <option key={tipo} value={tipo}>{prestadorTypeLabels[tipo]}</option>)}</select></label>
        <label><span>Telefone</span><input value={form.telefone} onChange={(event) => mudar("telefone", event.target.value)} inputMode="tel" placeholder="(71) 99999-0000" required /></label>
        <label><span>E-mail de acesso</span><input type="email" value={form.email} onChange={(event) => mudar("email", event.target.value)} autoComplete="off" required /></label>
        <label><span>Senha inicial (6 a 72 caracteres)</span><input type="text" value={form.senha} onChange={(event) => mudar("senha", event.target.value)} minLength={6} maxLength={72} autoComplete="off" required /></label>
        <label><span>Cidade</span><input value={form.cidade} onChange={(event) => mudar("cidade", event.target.value)} required /></label>
        <label><span>Bairro</span><input value={form.bairro} onChange={(event) => mudar("bairro", event.target.value)} required /></label>
        <label className="is-wide"><span>Serviços, separados por vírgula</span><input value={form.servicos} onChange={(event) => mudar("servicos", event.target.value)} placeholder="Consulta, Vacinação, Banho" required /></label>
        <label className="is-wide"><span>Apresentação (opcional)</span><textarea value={form.descricao} onChange={(event) => mudar("descricao", event.target.value)} maxLength={1000} rows={3} /></label>
        <p className="zoop-booking-hint is-wide">Passe o e-mail e a senha ao profissional. Ele define o horário de atendimento, a foto e o banner em &quot;Perfil e serviços&quot;.</p>
        {erro && <p className="zoop-auth-error is-wide" role="alert">{erro}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={salvando}>{salvando ? "Cadastrando..." : "Cadastrar profissional"}</button>
        </div>
      </form>
    </Modal>
  );
}

function EditarProfissional({ profissional, onClose, onSalvo }: { profissional: PrestadorResponseDto; onClose: () => void; onSalvo: (profissional: PrestadorResponseDto) => void }) {
  const [form, setForm] = useState<EditarProfissionalDto>({
    nome: profissional.nomePrestador, type: profissional.type, telefone: profissional.telefone ?? "", descricao: profissional.descricao ?? "",
    cidade: profissional.cidade ?? "", bairro: profissional.bairro ?? "", servicos: profissional.servicos ?? "",
  });
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");
  const mudar = (campo: keyof EditarProfissionalDto, valor: string) => setForm((atual) => ({ ...atual, [campo]: valor }));

  async function salvar(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErro("");
    setSalvando(true);
    try {
      onSalvo(await adminService.editarProfissional(profissional.id, { ...form, nome: form.nome.trim() }));
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível salvar os dados."));
      setSalvando(false);
    }
  }

  return (
    <Modal onClose={onClose} labelledBy="editar-profissional-title">
      <span className="zoop-eyebrow">Editar dados</span>
      <h2 id="editar-profissional-title">{profissional.nomePrestador}</h2>
      <form className="zoop-form-grid" onSubmit={salvar}>
        <label className="is-wide"><span>Nome do profissional ou do estabelecimento</span><input value={form.nome} onChange={(event) => mudar("nome", event.target.value)} maxLength={120} required /></label>
        <label><span>Tipo</span><select value={form.type} onChange={(event) => mudar("type", event.target.value)}>{(Object.keys(prestadorTypeLabels) as TipoPrestador[]).map((tipo) => <option key={tipo} value={tipo}>{prestadorTypeLabels[tipo]}</option>)}</select></label>
        <label><span>Telefone</span><input value={form.telefone} onChange={(event) => mudar("telefone", event.target.value)} inputMode="tel" maxLength={30} /></label>
        <label><span>Cidade</span><input value={form.cidade} onChange={(event) => mudar("cidade", event.target.value)} maxLength={120} required /></label>
        <label><span>Bairro</span><input value={form.bairro} onChange={(event) => mudar("bairro", event.target.value)} maxLength={120} /></label>
        <label className="is-wide"><span>Serviços, separados por vírgula</span><input value={form.servicos} onChange={(event) => mudar("servicos", event.target.value)} maxLength={500} /></label>
        <label className="is-wide"><span>Apresentação</span><textarea value={form.descricao} onChange={(event) => mudar("descricao", event.target.value)} maxLength={1000} rows={3} /></label>
        <p className="zoop-booking-hint is-wide">O profissional recebe um aviso de que os dados foram alterados. Horários, foto e banner continuam com ele.</p>
        {erro && <p className="zoop-auth-error is-wide" role="alert">{erro}</p>}
        <div className="zoop-modal-actions is-wide">
          <button className="zoop-secondary-button" type="button" onClick={onClose}>Voltar</button>
          <button className="zoop-primary-button" type="submit" disabled={salvando}>{salvando ? "Salvando..." : "Salvar dados"}</button>
        </div>
      </form>
    </Modal>
  );
}

export default function AdminProfissionaisPage() {
  const notice = useZoopNotice();
  const [texto, setTexto] = useState("");
  const [busca, setBusca] = useState("");
  const [pagina, setPagina] = useState(0);
  const [versao, setVersao] = useState(0);
  const [resultado, setResultado] = useState<{ chave: string; dados: Pagina<PrestadorResponseDto> } | null>(null);
  const [erroChave, setErroChave] = useState("");
  const [criando, setCriando] = useState(false);
  const [editando, setEditando] = useState<PrestadorResponseDto | null>(null);
  const [recusando, setRecusando] = useState<PrestadorResponseDto | null>(null);
  const [pendentes, setPendentes] = useState(false);
  const chave = `${busca}:${pendentes}:${pagina}:${versao}`;

  useEffect(() => {
    let cancelado = false;
    adminService.profissionais({ q: busca || undefined, page: pagina, pendentes: pendentes || undefined })
      .then((dados) => { if (!cancelado) setResultado({ chave, dados }); })
      .catch(() => { if (!cancelado) setErroChave(chave); });
    return () => {
      cancelado = true;
    };
  }, [busca, pendentes, pagina, chave]);

  const dados = resultado?.chave === chave ? resultado.dados : null;

  /** Rótulo do botão de isenção, ou vazio quando há assinatura em andamento no Stripe (aí a mudança é por lá). */
  function isencao(profissional: PrestadorResponseDto) {
    if (profissional.assinaturaStatus === "ISENTO") return "Passar a cobrar";
    if (profissional.assinaturaStatus === "PENDENTE" || profissional.assinaturaStatus === "CANCELADA") return "Isentar da mensalidade";
    return "";
  }

  async function alternarIsencao(profissional: PrestadorResponseDto) {
    const isentar = profissional.assinaturaStatus !== "ISENTO";
    try {
      await adminService.definirIsento(profissional.id, isentar);
      notice(isentar ? `${profissional.nomePrestador} agora é isento da mensalidade.` : `${profissional.nomePrestador} passa a ser cobrado: sai da busca até assinar.`);
      setVersao((atual) => atual + 1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível alterar a isenção."));
    }
  }

  async function verificar(profissional: PrestadorResponseDto) {
    const conceder = profissional.verificado === false;
    try {
      await adminService.definirVerificado(profissional.id, conceder);
      notice(conceder ? `${profissional.nomePrestador} agora tem o selo de verificado.` : `Selo de verificado retirado de ${profissional.nomePrestador}.`);
      setVersao((atual) => atual + 1);
    } catch (err) {
      notice(errorMessage(err, "Não foi possível alterar o selo."));
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Profissionais" description="Cadastre novos profissionais e consulte quem já está na rede." action={<button className="zoop-primary-button" type="button" onClick={() => setCriando(true)}><Plus /> Novo profissional</button>} />

      <form className="zoop-admin-busca zoop-reveal" role="search" onSubmit={(event) => { event.preventDefault(); setBusca(texto.trim()); setPagina(0); }}>
        <label><Search aria-hidden="true" /><input value={texto} onChange={(event) => setTexto(event.target.value)} placeholder="Buscar por nome ou serviço" aria-label="Buscar por nome ou serviço" /></label>
        <button className="zoop-secondary-button" type="submit">Buscar</button>
        <label className="zoop-admin-busca__filtro"><input type="checkbox" checked={pendentes} onChange={(event) => { setPendentes(event.target.checked); setPagina(0); }} /> Aguardando verificação</label>
      </form>

      {erroChave === chave ? (
        <ErrorState message="Não foi possível carregar os profissionais." onRetry={() => setVersao((atual) => atual + 1)} />
      ) : !dados ? (
        <LoadingState label="Carregando profissionais..." />
      ) : dados.itens.length === 0 ? (
        <EmptyState title="Nenhum profissional encontrado" description={pendentes ? "Ninguém aguardando a verificação." : "Tente outro termo ou cadastre um novo profissional."} icon={<Stethoscope />} />
      ) : (
        <>
          <section className="zoop-panel zoop-admin-lista zoop-reveal" aria-label={`${dados.total} profissionais`}>
            {dados.itens.map((profissional) => (
              <article key={profissional.id}>
                <PersonAvatar initials={initialsOf(profissional.nomePrestador)} name={profissional.nomePrestador} tone="teal" size="sm" photoUrl={profissional.fotoUrl} />
                <span><strong>{profissional.nomePrestador}</strong><small>{formatPrestadorType(profissional.type)} · {placeOf(profissional)} · {profissional.email}</small>{profissional.verificacao && <DadosDaVerificacao verificacao={profissional.verificacao} />}</span>
                <div className="zoop-admin-lista__estado">
                  {profissional.assinaturaStatus && <StatusPill tone={assinaturas[profissional.assinaturaStatus].tom}>{assinaturas[profissional.assinaturaStatus].rotulo}</StatusPill>}
                  <small className="zoop-admin-lista__nota"><Star fill="currentColor" aria-hidden="true" /> {formatRating(profissional.avaliacaoMedia)}</small>
                </div>
                <div className="zoop-admin-lista__acoes">
                  <button className="zoop-text-button" type="button" onClick={() => setEditando(profissional)}>Editar dados</button>
                  {isencao(profissional) && <button className="zoop-text-button" type="button" onClick={() => alternarIsencao(profissional)}>{isencao(profissional)}</button>}
                  <button className="zoop-text-button" type="button" onClick={() => verificar(profissional)}>{profissional.verificado === false ? "Conceder selo de verificado" : "Retirar selo de verificado"}</button>
                  {profissional.verificado === false && !profissional.verificacao?.recusadaEm && <button className="zoop-text-button" type="button" onClick={() => setRecusando(profissional)}>Recusar selo</button>}
                  <Link className="zoop-text-button" href={`/profissionais/${profissional.id}`}>Ver perfil</Link>
                </div>
              </article>
            ))}
          </section>
          {dados.totalPaginas > 1 && (
            <nav className="zoop-pagination" aria-label="Páginas de profissionais">
              <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina - 1)} disabled={pagina === 0}>Anterior</button>
              <span>Página {pagina + 1} de {dados.totalPaginas} · {dados.total} profissionais</span>
              <button className="zoop-secondary-button" type="button" onClick={() => setPagina(pagina + 1)} disabled={pagina + 1 >= dados.totalPaginas}>Próxima</button>
            </nav>
          )}
        </>
      )}

      {editando && (
        <EditarProfissional
          profissional={editando}
          onClose={() => setEditando(null)}
          onSalvo={(profissional) => {
            setEditando(null);
            setVersao((atual) => atual + 1);
            notice(`Dados de ${profissional.nomePrestador} salvos.`);
          }}
        />
      )}

      {recusando && (
        <RecusarSelo
          profissional={recusando}
          onClose={() => setRecusando(null)}
          onRecusado={() => {
            notice(`Selo recusado. ${recusando.nomePrestador} recebeu o motivo.`);
            setRecusando(null);
            setVersao((atual) => atual + 1);
          }}
        />
      )}

      {criando && (
        <NovoProfissional
          onClose={() => setCriando(false)}
          onCriado={(profissional) => {
            setCriando(false);
            setBusca("");
            setTexto("");
            setPagina(0);
            setVersao((atual) => atual + 1);
            notice(`${profissional.nomePrestador} foi cadastrado.`);
          }}
        />
      )}
    </div>
  );
}
