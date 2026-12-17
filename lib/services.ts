import { api } from "./api";
import type {
  BuscaPrestadoresParams,
  Periodo,
  RelatorioProfissional,
  LocalDto,
  Pagina,
  AgendamentoRequestDto,
  AgendamentoResponseDto,
  AtualizarPerfilDto,
  LoginRequestDto,
  MeResponse,
  PetRequestDto,
  PetResponseDto,
  PrestadorResponseDto,
  RegisterRequestDto,
  ReviewRequestDto,
  ReviewResponseDto,
  TokenResponseDto,
  AdminResumo,
  Assinatura,
  AdminUsuario,
  ChatConversa,
  ChatGrupoResumo,
  ChatMembro,
  ChatMensagem,
  ComunidadeAutor,
  ComunidadeComentario,
  ComunidadeDenuncia,
  EditarProfissionalDto,
  MensagemDenunciada,
  ComunidadePerfil,
  ComunidadePost,
  DecisaoModeracao,
  PostTipo,
  ReacaoTipo,
  Notificacao,
  NovoPrestadorDto,
} from "./types";

export const authService = {
  login: (data: LoginRequestDto) =>
    api.post<TokenResponseDto>("/auth/login", data).then((r) => r.data),
  register: (data: RegisterRequestDto) =>
    api.post("/auth/register", data).then((r) => r.data),
  /** Cadastro feito pelo próprio profissional; com a cobrança ligada, a conta nasce aguardando a assinatura. */
  registerProfissional: (data: NovoPrestadorDto) => api.post("/auth/register-profissional", data).then((r) => r.data),
  me: () => api.get<MeResponse>("/auth/me").then((r) => r.data),
  /** E-mail da equipe, para quem esqueceu a senha. */
  contato: () => api.get<{ email: string }>("/auth/contato").then((r) => r.data.email),
  /** ID do cliente do login com Google; vazio quando está desligado. */
  googleClientId: () => api.get<{ clientId: string }>("/auth/google").then((r) => r.data.clientId),
  /** Entra com o Google; sem conta, só cria uma (de tutor) quando aceitouTermos. */
  loginGoogle: (credencial: string, aceitouTermos = false) =>
    api.post<TokenResponseDto>("/auth/google", { credencial, aceitouTermos }).then((r) => r.data),
};

export const usuarioService = {
  /** Troca o token atual (ainda válido) por um novo. */
  renovarToken: () => api.post<TokenResponseDto>("/usuarios/me/renovar-token").then((r) => r.data),
  /** Exclui a conta de vez: pede a senha, apaga os dados pessoais e encerra a mensalidade. */
  excluirConta: (confirmacao: { senha?: string; credencialGoogle?: string }) => api.post<void>("/usuarios/me/excluir", confirmacao).then(() => undefined),
  /** Troca a senha (confirma com a atual ou, nas contas criadas pelo Google, com um login novo nele). */
  trocarSenha: (dados: { senhaAtual?: string; credencialGoogle?: string; novaSenha: string }) => api.put<void>("/usuarios/me/senha", dados).then(() => undefined),
  /** Cópia de tudo o que a Zoop guarda sobre a conta (LGPD, art. 18). */
  meusDados: () => api.get<Record<string, unknown>>("/usuarios/me/dados").then((r) => r.data),
  /** Foto de perfil do tutor (profissionais usam prestadorService.uploadFoto). */
  uploadFoto: (file: File) => {
    const form = new FormData();
    form.append("file", file);
    return api.post<MeResponse>("/usuarios/me/foto", form).then((r) => r.data);
  },
};

export const petService = {
  listar: () => api.get<PetResponseDto[]>("/pets").then((r) => r.data),
  buscarPorId: (id: number) =>
    api.get<PetResponseDto>(`/pets/${id}`).then((r) => r.data),
  cadastrar: (data: PetRequestDto) =>
    api.post<PetResponseDto>("/pets", data).then((r) => r.data),
  uploadFoto: (petId: number, file: File) => {
    const form = new FormData();
    form.append("file", file);
    return api
      .post<PetResponseDto>(`/pets/${petId}/upload-foto`, form)
      .then((r) => r.data);
  },
  atualizar: (id: number, data: PetRequestDto) =>
    api.put<PetResponseDto>(`/pets/${id}`, data).then((r) => r.data),
  removerFoto: (id: number) =>
    api.delete<PetResponseDto>(`/pets/${id}/foto`).then((r) => r.data),
  remover: (id: number) => api.delete(`/pets/${id}`).then((r) => r.data),
};

/** Profissionais favoritos do tutor (pelo ID do usuário do profissional). */
export const favoritoService = {
  listar: () => api.get<PrestadorResponseDto[]>("/favoritos").then((r) => r.data),
  favoritar: (prestadorId: number) => api.put(`/favoritos/${prestadorId}`),
  desfavoritar: (prestadorId: number) => api.delete(`/favoritos/${prestadorId}`),
};

export const prestadorService = {
  listar: () =>
    api.get<PrestadorResponseDto[]>("/prestadores").then((r) => r.data),
  buscarPorId: (id: number) =>
    api.get<PrestadorResponseDto>(`/prestadores/${id}`).then((r) => r.data),
  atualizarPerfil: (data: AtualizarPerfilDto) =>
    api
      .patch<PrestadorResponseDto>("/prestadores/meu-perfil", data)
      .then((r) => r.data),
  listarProximos: (lat: number, lng: number, raio = 50) =>
    api
      .get<PrestadorResponseDto[]>(
        `/prestadores/proximos?lat=${lat}&lng=${lng}&raio=${raio}`
      )
      .then((r) => r.data),
  listarTopAvaliados: (limit = 10) =>
    api
      .get<PrestadorResponseDto[]>(`/prestadores/top-avaliados?limit=${limit}`)
      .then((r) => r.data),
  /** Busca paginada no servidor (texto, tipos, local, bairros, nota mínima e ordenação). */
  buscar: ({ tipos, bairros, ...rest }: BuscaPrestadoresParams = {}) => {
    const params = new URLSearchParams();
    Object.entries(rest).forEach(([key, value]) => {
      if (value !== undefined && value !== "" && value !== 0) params.set(key, String(value));
    });
    if (rest.page === 0) params.set("page", "0");
    if (tipos?.length) params.set("tipos", tipos.join(","));
    if (bairros?.length) params.set("bairros", bairros.join(","));
    return api.get<Pagina<PrestadorResponseDto>>(`/prestadores/busca?${params}`).then((r) => r.data);
  },
  /** Bairros e cidades onde há prestadores. */
  locais: () => api.get<LocalDto[]>("/prestadores/locais").then((r) => r.data),
  /** Avaliações públicas do prestador, mais recentes primeiro. */
  avaliacoes: (id: number, page = 0, size = 5) =>
    api.get<Pagina<ReviewResponseDto>>(`/prestadores/${id}/avaliacoes?page=${page}&size=${size}`).then((r) => r.data),
  /** Horários (HH:mm) já ocupados do prestador no dia (yyyy-MM-dd). */
  /** Com o serviço, num profissional que atende serviços diferentes juntos, só contam os do mesmo serviço. */
  horariosOcupados: (id: number, dia: string, servico?: string | null) =>
    api.get<string[]>(`/prestadores/${id}/horarios-ocupados`, { params: { data: dia, servico: servico || undefined } }).then((r) => r.data),
  /** Horários (HH:mm) já confirmados pelo prestador no dia: a tela de agendamento nem mostra esses. */
  horariosConfirmados: (id: number, dia: string, servico?: string | null) =>
    api.get<string[]>(`/prestadores/${id}/horarios-confirmados`, { params: { data: dia, servico: servico || undefined } }).then((r) => r.data),
  uploadFoto: (file: File) => uploadArquivo("/prestadores/upload-foto", file),
  uploadBanner: (file: File) => uploadArquivo("/prestadores/upload-banner", file),
  removerBanner: () =>
    api.delete<PrestadorResponseDto>("/prestadores/banner").then((r) => r.data),
};

function uploadArquivo(path: string, file: File) {
  const form = new FormData();
  form.append("file", file);
  return api.post<PrestadorResponseDto>(path, form).then((r) => r.data);
}

export const agendamentoService = {
  /** Sem período devolve todos; `de`/`ate` (yyyy-MM-dd, inclusive) filtram no servidor. */
  listar: (periodo: { de?: string; ate?: string } = {}) => {
    const params = new URLSearchParams();
    if (periodo.de) params.set("de", periodo.de);
    if (periodo.ate) params.set("ate", periodo.ate);
    const query = params.toString();
    return api.get<AgendamentoResponseDto[]>(`/appointment${query ? `?${query}` : ""}`).then((r) => r.data);
  },
  criar: (data: AgendamentoRequestDto) =>
    api.post<AgendamentoResponseDto>("/appointment", data).then((r) => r.data),
  atualizar: (id: number, data: Partial<AgendamentoRequestDto>) =>
    api
      .put<AgendamentoResponseDto>(`/appointment/${id}`, data)
      .then((r) => r.data),
  remover: (id: number) => api.delete(`/appointment/${id}`).then((r) => r.data),
  /** Com `serie`, aplica também aos próximos da mesma série semanal que estão no mesmo status. */
  atualizarStatus: (id: number, status: string, serie = false) =>
    api
      .patch<AgendamentoResponseDto>(
        `/appointment/${id}/status?status=${status}${serie ? "&serie=true" : ""}`
      )
      .then((r) => r.data),
  /** Profissional sugere outro horário (dd/MM/yyyy HH:mm:ss); o atual vale até o tutor responder. */
  proporHorario: (id: number, data: { dataHora: string; motivo?: string }) =>
    api.patch<AgendamentoResponseDto>(`/appointment/${id}/proposta`, data).then((r) => r.data),
  /** Tutor aceita o horário proposto pelo profissional. */
  aceitarProposta: (id: number) =>
    api.patch<AgendamentoResponseDto>(`/appointment/${id}/proposta/aceitar`).then((r) => r.data),
};

export const relatorioService = {
  /** Totais do profissional autenticado no período (yyyy-MM-dd, inclusive). */
  profissional: ({ de, ate }: Periodo) =>
    api.get<RelatorioProfissional>(`/relatorios/profissional?de=${de}&ate=${ate}`).then((r) => r.data),
  /** CSV dos atendimentos do período. Vai por axios (e não por link) porque o JWT segue no cabeçalho. */
  baixarCsv: ({ de, ate }: Periodo) =>
    api
      .get<Blob>(`/relatorios/profissional/atendimentos.csv?de=${de}&ate=${ate}`, { responseType: "blob" })
      .then((r) => r.data),
};

export const reviewService = {
  listar: () => api.get<ReviewResponseDto[]>("/reviews").then((r) => r.data),
  criar: (data: ReviewRequestDto) =>
    api.post<ReviewResponseDto>("/reviews", data).then((r) => r.data),
  remover: (id: number) => api.delete(`/reviews/${id}`).then((r) => r.data),
  /** Texto vazio apaga a resposta. */
  responder: (id: number, resposta: string) =>
    api.put<ReviewResponseDto>(`/reviews/${id}/resposta`, { resposta }).then((r) => r.data),
};

export const comunidadeService = {
  /** Pessoas pelo nome (a partir de 2 letras). */
  buscarPerfis: (q: string) => api.get<ComunidadeAutor[]>("/comunidade/perfis", { params: { q } }).then((r) => r.data),
  listar: (params: { tipo?: PostTipo; meus?: boolean; autorId?: number; q?: string; salvos?: boolean; seguindo?: boolean; page?: number }) =>
    api.get<Pagina<ComunidadePost>>("/comunidade/posts", { params }).then((r) => r.data),
  /** `"me"` devolve o perfil do próprio usuário. */
  perfil: (id: number | "me") => api.get<ComunidadePerfil>(`/comunidade/perfis/${id}`).then((r) => r.data),
  editarPerfil: (dados: { bio: string; cidade: string; mostrarPets: boolean }) =>
    api.put<ComunidadePerfil>("/comunidade/perfil", dados).then((r) => r.data),
  publicar: ({ texto, tipo, petId, fotos }: { texto: string; tipo: PostTipo; petId?: number; fotos: File[] }) => {
    const form = new FormData();
    form.append("texto", texto);
    form.append("tipo", tipo);
    if (petId) form.append("petId", String(petId));
    fotos.forEach((foto) => form.append("fotos", foto));
    return api.post<ComunidadePost>("/comunidade/posts", form).then((r) => r.data);
  },
  excluir: (id: number) => api.delete(`/comunidade/posts/${id}`).then((r) => r.data),
  /** Só o autor; devolve a publicação com o texto novo e a data da edição. */
  editar: (id: number, dados: { texto: string; tipo: PostTipo }) => api.put<ComunidadePost>(`/comunidade/posts/${id}`, dados).then((r) => r.data),
  salvar: (id: number, salvar: boolean) =>
    (salvar ? api.put(`/comunidade/posts/${id}/salvo`) : api.delete(`/comunidade/posts/${id}/salvo`)).then((r) => r.data),
  seguir: (usuarioId: number, seguir: boolean) =>
    (seguir ? api.put(`/comunidade/perfis/${usuarioId}/seguir`) : api.delete(`/comunidade/perfis/${usuarioId}/seguir`)).then((r) => r.data),
  comentarios: (postId: number) =>
    api.get<ComunidadeComentario[]>(`/comunidade/posts/${postId}/comentarios`).then((r) => r.data),
  comentar: (postId: number, texto: string) =>
    api.post<ComunidadeComentario>(`/comunidade/posts/${postId}/comentarios`, { texto }).then((r) => r.data),
  excluirComentario: (id: number) => api.delete(`/comunidade/comentarios/${id}`).then((r) => r.data),
  /** `null` retira a reação. */
  reagir: (postId: number, tipo: ReacaoTipo | null) =>
    (tipo ? api.put(`/comunidade/posts/${postId}/reacao`, { tipo }) : api.delete(`/comunidade/posts/${postId}/reacao`)).then((r) => r.data),
  denunciar: (alvo: { postId?: number; comentarioId?: number; conversaId?: number }, motivo: string) =>
    api.post("/comunidade/denuncias", { ...alvo, motivo }).then((r) => r.data),
  denuncias: () => api.get<ComunidadeDenuncia[]>("/comunidade/moderacao/denuncias").then((r) => r.data),
  decidir: (id: number, decisao: DecisaoModeracao, motivo?: string) =>
    api.post(`/comunidade/moderacao/denuncias/${id}/decisao`, { decisao, motivo }).then((r) => r.data),
  /** Conversa denunciada: o admin só a lê enquanto a denúncia está pendente. */
  mensagensDenunciadas: (denunciaId: number) =>
    api.get<MensagemDenunciada[]>(`/comunidade/moderacao/denuncias/${denunciaId}/mensagens`).then((r) => r.data),
  midiaDenunciada: (denunciaId: number, arquivo: string) =>
    api.get<Blob>(`/comunidade/moderacao/denuncias/${denunciaId}/midia/${arquivo}`, { responseType: "blob" }).then((r) => r.data),
  /** Fotos das publicações em que o pet foi marcado. */
  fotosDoPet: (petId: number) => api.get<string[]>(`/comunidade/pets/${petId}/fotos`).then((r) => r.data),
  /** As fotos exigem o token, então não podem ser usadas direto em `<img src>`. */
  midia: (arquivo: string) =>
    api.get<Blob>(`/comunidade/midia/${arquivo}`, { responseType: "blob" }).then((r) => r.data),
};

export const chatService = {
  conversas: () => api.get<ChatConversa[]>("/chat/conversas").then((r) => r.data),
  /** Abre (ou reabre) a conversa direta com outra pessoa (id de usuário). */
  iniciar: (usuarioId: number) => api.post<ChatConversa>("/chat/conversas", { usuarioId }).then((r) => r.data),
  definirBloqueio: (conversaId: number, valor: boolean) =>
    api.put<ChatConversa>(`/chat/conversas/${conversaId}/bloqueio`, null, { params: { valor } }).then((r) => r.data),
  /** Com `depoisDe`, só as mensagens mais novas que essa. Ler marca a conversa como lida. */
  mensagens: (conversaId: number, depoisDe?: number) =>
    api.get<ChatMensagem[]>(`/chat/conversas/${conversaId}/mensagens`, { params: { depoisDe } }).then((r) => r.data),
  enviar: (conversaId: number, texto: string, foto?: File | null) => {
    const form = new FormData();
    if (texto) form.append("texto", texto);
    if (foto) form.append("foto", foto);
    return api.post<ChatMensagem>(`/chat/conversas/${conversaId}/mensagens`, form).then((r) => r.data);
  },
  naoLidas: () => api.get<{ total: number }>("/chat/nao-lidas").then((r) => r.data.total),
  midia: (arquivo: string) => api.get<Blob>(`/chat/midia/${arquivo}`, { responseType: "blob" }).then((r) => r.data),
};

export type DadosGrupo = { nome: string; descricao?: string; publico: boolean };

export const grupoService = {
  /** Grupos públicos pelo nome; sem termo, os mais movimentados. */
  buscar: (q?: string) => api.get<ChatGrupoResumo[]>("/chat/grupos", { params: { q } }).then((r) => r.data),
  criar: (dados: DadosGrupo) => api.post<ChatConversa>("/chat/grupos", dados).then((r) => r.data),
  editar: (id: number, dados: DadosGrupo) => api.put<ChatConversa>(`/chat/grupos/${id}`, dados).then((r) => r.data),
  trocarFoto: (id: number, foto: File) => {
    const form = new FormData();
    form.append("foto", foto);
    return api.post<ChatConversa>(`/chat/grupos/${id}/foto`, form).then((r) => r.data);
  },
  excluir: (id: number) => api.delete(`/chat/grupos/${id}`),
  entrar: (id: number) => api.post<ChatConversa>(`/chat/grupos/${id}/entrar`).then((r) => r.data),
  membros: (id: number) => api.get<ChatMembro[]>(`/chat/grupos/${id}/membros`).then((r) => r.data),
  adicionar: (id: number, usuarioId: number) => api.post<ChatMembro>(`/chat/grupos/${id}/membros`, { usuarioId }).then((r) => r.data),
  /** Administrador remove alguém; com o próprio id, sai do grupo. */
  remover: (id: number, usuarioId: number) => api.delete(`/chat/grupos/${id}/membros/${usuarioId}`),
  definirAdmin: (id: number, usuarioId: number, valor: boolean) => api.put(`/chat/grupos/${id}/membros/${usuarioId}/admin`, null, { params: { valor } }),
};

export const adminService = {
  /** Avisos do grupo "Avisos Zoop", do mais novo ao mais antigo. */
  avisos: () => api.get<ChatMensagem[]>("/admin/avisos").then((r) => r.data),
  publicarAviso: (texto: string) => api.post<ChatMensagem>("/admin/avisos", { texto }).then((r) => r.data),
  resumo: () => api.get<AdminResumo>("/admin/resumo").then((r) => r.data),
  usuarios: (params: { q?: string; page?: number }) =>
    api.get<Pagina<AdminUsuario>>("/admin/usuarios", { params }).then((r) => r.data),
  /** Desativada, a conta não entra mais no site. */
  definirAtivo: (id: number, valor: boolean) => api.put(`/admin/usuarios/${id}/ativo`, null, { params: { valor } }).then((r) => r.data),
  /** Isenta o profissional da mensalidade (true) ou passa a cobrá-lo (false). */
  definirIsento: (id: number, valor: boolean) => api.put(`/admin/profissionais/${id}/isento`, null, { params: { valor } }).then((r) => r.data),
  /** Recuperação de senha: define uma senha nova, que o admin repassa à pessoa. */
  redefinirSenha: (id: number, senha: string) => api.put(`/admin/usuarios/${id}/senha`, { senha }).then((r) => r.data),
  /** Todos os profissionais, inclusive os que não estão com a mensalidade em dia. */
  profissionais: (params: { q?: string; page?: number; pendentes?: boolean }) =>
    api.get<Pagina<PrestadorResponseDto>>("/admin/profissionais", { params }).then((r) => r.data),
  editarProfissional: (id: number, data: EditarProfissionalDto) =>
    api.put<PrestadorResponseDto>(`/admin/profissionais/${id}`, data).then((r) => r.data),
  definirVerificado: (id: number, valor: boolean) =>
    api.put(`/admin/profissionais/${id}/verificado`, null, { params: { valor } }).then((r) => r.data),
  recusarVerificacao: (id: number, motivo: string) =>
    api.put(`/admin/profissionais/${id}/verificacao/recusa`, { motivo }).then((r) => r.data),
  /** O profissional entra com o e-mail e a senha definidos aqui. */
  criarProfissional: (data: NovoPrestadorDto) => api.post<PrestadorResponseDto>("/prestadores", data).then((r) => r.data),
};

export const notificacaoService = {
  listar: () => api.get<Notificacao[]>("/notificacoes").then((r) => r.data),
  naoLidas: () => api.get<{ total: number }>("/notificacoes/nao-lidas").then((r) => r.data.total),
  /** Os dois selos do topo (notificações e mensagens) numa chamada só. */
  contadores: () => api.get<{ notificacoes: number; mensagens: number }>("/notificacoes/contadores").then((r) => r.data),
  marcarLidas: () => api.post("/notificacoes/lidas").then((r) => r.data),
  /** Histórico completo, paginado. */
  todas: (page: number) => api.get<Pagina<Notificacao>>("/notificacoes/todas", { params: { page } }).then((r) => r.data),
  apagar: (id: number) => api.delete(`/notificacoes/${id}`).then((r) => r.data),
  apagarTodas: () => api.delete("/notificacoes").then((r) => r.data),
};

export const assinaturaService = {
  situacao: () => api.get<Assinatura>("/assinatura").then((r) => r.data),
  /** Endereço da página de pagamento do Stripe. */
  checkout: () => api.post<{ url: string }>("/assinatura/checkout").then((r) => r.data.url),
  /** Endereço do portal do Stripe: cartão, faturas e cancelamento. */
  portal: () => api.post<{ url: string }>("/assinatura/portal").then((r) => r.data.url),
};
