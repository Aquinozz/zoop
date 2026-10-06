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
} from "./types";

export const authService = {
  login: (data: LoginRequestDto) =>
    api.post<TokenResponseDto>("/auth/login", data).then((r) => r.data),
  register: (data: RegisterRequestDto) =>
    api.post("/auth/register", data).then((r) => r.data),
  me: () => api.get<MeResponse>("/auth/me").then((r) => r.data),
};

export const usuarioService = {
  /** Troca o token atual (ainda válido) por um novo. */
  renovarToken: () => api.post<TokenResponseDto>("/usuarios/me/renovar-token").then((r) => r.data),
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
  horariosOcupados: (id: number, dia: string) =>
    api.get<string[]>(`/prestadores/${id}/horarios-ocupados?data=${dia}`).then((r) => r.data),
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
  atualizarStatus: (id: number, status: string) =>
    api
      .patch<AgendamentoResponseDto>(
        `/appointment/${id}/status?status=${status}`
      )
      .then((r) => r.data),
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
};