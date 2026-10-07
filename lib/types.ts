export type UserRole = "ROLE_TUTOR" | "ROLE_PROFISSIONAL" | "ROLE_ADMIN";

export type TipoPrestador =
  | "CLINICA_VETERINARIA"
  | "VETERINARIO"
  | "PETSHOP"
  | "PASSEADOR"
  | "CRECHE_PET"
  | "BANHO_E_TOSA"
  | "PET_SITTER";

export interface LoginRequestDto {
  email: string;
  senha: string;
}

export interface RegisterRequestDto {
  nome: string;
  email: string;
  senha: string;
}

export interface TokenResponseDto {
  token: string;
  expiresIn: number;
}

export interface MeResponse {
  id: number;
  nome: string;
  email: string;
  role: UserRole;
  prestadorModelId?: number;
  telefone?: string;
  servicos?: string;
  descricao?: string;
  cidade?: string;
  bairro?: string;
  type?: TipoPrestador;
  horarioFuncionamento?: string;
  fotoUrl?: string;
}

export interface TutorResponseDto {
  id: number;
  nome: string;
  email: string;
  fotoUrl?: string;
}

export interface PetResponseDto {
  id: number;
  nome: string;
  especie: string;
  raca: string;
  idade: number;
  fotoUrl?: string;
  tutor: TutorResponseDto;
}

export interface PetRequestDto {
  nome: string;
  especie: string;
  raca: string;
  idade: number;
  tutorId: number;
}

export interface PrestadorResponseDto {
  id: number;
  nomePrestador: string;
  email: string;
  telefone?: string;
  avaliacaoMedia?: number;
  servicos?: string;
  descricao?: string;
  cidade?: string;
  bairro?: string;
  type: TipoPrestador;
  horarioFuncionamento?: string;
  latitude?: number;
  longitude?: number;
  distanciaKm?: number;
  fotoUrl?: string;
  bannerUrl?: string;
}

export interface AtualizarPerfilDto {
  telefone?: string;
  descricao?: string;
  cidade?: string;
  bairro?: string;
  servicos?: string;
  horarioFuncionamento?: string;
  latitude?: number;
  longitude?: number;
  fotoUrl?: string;
}

export type AppointmentStatus =
  | "AGENDADO"
  | "CONFIRMADO"
  | "FINALIZADO"
  | "CANCELADO";

export interface AgendamentoRequestDto {
  tutorId: number;
  petId: number;
  prestadorId: number;
  dataHora: string;
  servico?: string;
  atendimentoDomiciliar?: boolean;
  enderecoAtendimento?: string;
  latitudeAtendimento?: number;
  longitudeAtendimento?: number;
}

export interface AgendamentoResponseDto {
  id: number;
  dataHora: string;
  status: AppointmentStatus;
  servico?: string;
  atendimentoDomiciliar?: boolean;
  enderecoAtendimento?: string;
  latitudeAtendimento?: number | null;
  longitudeAtendimento?: number | null;
  tutor: TutorResponseDto;
  pet: PetResponseDto;
  prestador: PrestadorResponseDto;
}

export interface ReviewRequestDto {
  tutorId: number;
  prestadorId: number;
  agendamentoId: number;
  nota: number;
  comentario?: string;
}

export interface ReviewResponseDto {
  id: number;
  nota: number;
  comentario?: string;
  dataCriacao: string;
  agendamentoId?: number;
  tutorId: number;
  tutorNome: string;
  tutorFotoUrl?: string;
  prestadorId: number;
  prestadorNome: string;
  prestadorCidade?: string;
  prestadorBairro?: string;
}

/** Resposta paginada da API. */
export interface Pagina<T> {
  itens: T[];
  pagina: number;
  tamanho: number;
  total: number;
  totalPaginas: number;
}

export interface LocalDto {
  bairro: string;
  cidade?: string;
}

export interface BuscaPrestadoresParams {
  q?: string;
  tipos?: TipoPrestador[];
  local?: string;
  bairros?: string[];
  notaMin?: number;
  ordem?: "relevancia" | "avaliacao" | "nome";
  page?: number;
  size?: number;
}

/** Relatório consolidado do profissional em um período (GET /relatorios/profissional). */
export interface RelatorioProfissional {
  periodo: { de: string; ate: string; granularidade: "DIA" | "MES" };
  resumo: {
    total: number;
    finalizados: number;
    cancelados: number;
    pendentes: number;
    taxaConclusao: number;
    taxaCancelamento: number;
    domiciliares: number;
    clientesAtendidos: number;
    clientesNovos: number;
    petsAtendidos: number;
    notaMedia: number | null;
    totalAvaliacoes: number;
  };
  porStatus: { status: AppointmentStatus; total: number }[];
  porServico: { servico: string; total: number }[];
  serie: { rotulo: string; total: number; finalizados: number; cancelados: number }[];
  topClientes: { tutorNome: string; total: number }[];
  distribuicaoNotas: { nota: number; total: number }[];
}

export interface Periodo {
  de: string;
  ate: string;
}
