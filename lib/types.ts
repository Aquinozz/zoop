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
  aceitouTermos: boolean;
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
  /** Só para profissionais: falso quando a mensalidade não está em dia e o painel fica restrito à assinatura. */
  assinaturaEmDia?: boolean | null;
  /** Falso nas contas criadas pelo Google: a exclusão é confirmada com o Google em vez da senha. */
  senhaDefinida?: boolean;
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
  pesoKg?: number | null;
  alergias?: string | null;
  medicacao?: string | null;
  cuidados?: string | null;
  vacinas?: VacinaPet[];
  tutor: TutorResponseDto;
}

/** Vacina aplicada; `data` em yyyy-MM-dd. */
export interface VacinaPet {
  nome: string;
  data: string;
}

export interface PetRequestDto {
  nome: string;
  especie: string;
  raca: string;
  idade: number;
  tutorId: number;
  pesoKg?: number | null;
  alergias?: string | null;
  medicacao?: string | null;
  cuidados?: string | null;
  /** Ausente mantém as vacinas; lista (mesmo vazia) substitui. */
  vacinas?: VacinaPet[];
}

export type DiaSemana = "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY";

/** Período de atendimento de um dia da semana; `abre` e `fecha` em HH:mm. */
export interface HorarioDia {
  dia: DiaSemana;
  abre: string;
  fecha: string;
}

/** Período de um serviço com horário próprio (o serviço que não tem segue a semana de atendimento). */
export interface HorarioServico extends HorarioDia {
  servico: string;
}

/** Preço de um serviço, em reais. O serviço sem preço é "A combinar". */
export interface PrecoServico {
  servico: string;
  preco: number;
  /** Valor por hora de atendimento ("R$ 40/h"); ausente = preço fixo do serviço. */
  porHora?: boolean;
}

/** O profissional dentro de um agendamento: só o que as listas mostram. O perfil inteiro vem de prestadorService.buscarPorId. */
export type PrestadorResumo = Pick<PrestadorResponseDto, "id" | "nomePrestador" | "type" | "fotoUrl" | "email" | "telefone" | "bairro" | "cidade" | "latitude" | "longitude" | "antecedenciaCancelamentoHoras">;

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
  /** Semana de atendimento; só vem no perfil individual. Vazio = agenda ainda não configurada. */
  horarios?: HorarioDia[];
  /** Horário próprio de alguns serviços; só vem no perfil individual. */
  horariosPorServico?: HorarioServico[];
  /** Aceita serviços diferentes no mesmo horário (o mesmo serviço, nunca); só vem no perfil individual. */
  atendeServicosJuntos?: boolean;
  /** Preço de cada serviço; só vem no perfil individual. O que não aparece é "A combinar". */
  precos?: PrecoServico[];
  /** Menor preço dos serviços (vem também nas listagens); ausente = tudo a combinar. */
  precoMinimo?: number | null;
  /** Datas (yyyy-MM-dd) em que o profissional não atende. */
  diasBloqueados?: string[];
  latitude?: number;
  longitude?: number;
  distanciaKm?: number;
  /** Minutos de carro com o trânsito do momento (só na busca por perto, quando o backend tem o Mapbox). */
  tempoCarroMin?: number;
  fotoUrl?: string;
  bannerUrl?: string;
  /** Falso quando a mensalidade não está em dia: o perfil abre, mas não aceita agendamento nem mensagem. */
  disponivel?: boolean;
  /** Selo concedido pelo admin. */
  verificado?: boolean;
  /** Horas de antecedência para o tutor cancelar ou remarcar um atendimento confirmado; ausente = sem prazo. */
  antecedenciaCancelamentoHoras?: number | null;
  /** Só vem nas respostas do painel do admin. */
  assinaturaStatus?: AssinaturaStatus | null;
  /** Dados para a equipe decidir o selo; só vem no painel do admin. */
  verificacao?: VerificacaoProfissional | null;
}

export interface VerificacaoProfissional {
  /** CPF (11 dígitos) ou CNPJ (14), só números. */
  documento?: string | null;
  crmv?: string | null;
  crmvUf?: string | null;
  /** Da consulta à Receita no cadastro; nulo = não foi possível consultar. */
  cnpjSituacao?: string | null;
  cnpjCnae?: string | null;
  cnpjRazaoSocial?: string | null;
  recusadaEm?: string | null;
  motivo?: string | null;
}

export interface AtualizarPerfilDto {
  telefone?: string;
  descricao?: string;
  cidade?: string;
  bairro?: string;
  servicos?: string;
  horarioFuncionamento?: string;
  horarios?: HorarioDia[];
  horariosPorServico?: HorarioServico[];
  atendeServicosJuntos?: boolean;
  /** 0 tira o prazo de cancelamento. */
  antecedenciaCancelamentoHoras?: number;
  precos?: PrecoServico[];
  diasBloqueados?: string[];
  latitude?: number;
  longitude?: number;
  fotoUrl?: string;
}

export type AppointmentStatus =
  | "AGENDADO"
  | "CONFIRMADO"
  | "FINALIZADO"
  | "CANCELADO"
  | "NAO_COMPARECEU";

export interface AgendamentoRequestDto {
  tutorId: number;
  petId: number;
  prestadorId: number;
  dataHora: string;
  servico?: string;
  /** Só para serviço cobrado por hora: 30 a 480 minutos, de 30 em 30. Sem ela, 30. */
  duracaoMinutos?: number;
  /** Repete no mesmo dia da semana e horário por 2 a 12 semanas. Sem ele, agendamento avulso. */
  repetirSemanas?: number;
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
  prestador: PrestadorResumo;
  /** Novo horário sugerido pelo profissional, aguardando a resposta do tutor. */
  dataHoraProposta?: string | null;
  motivoProposta?: string | null;
  /** Minutos de atendimento (30, ou o que o tutor escolheu num serviço cobrado por hora). */
  duracaoMinutos?: number;
  /** Código comum aos agendamentos criados juntos como "toda semana"; nulo no avulso. */
  serie?: string | null;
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
  /** Resposta pública do profissional avaliado. */
  resposta?: string;
  respostaEm?: string;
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
  /** Só quem tem algum serviço até esse valor, em reais. */
  precoMax?: number;
  ordem?: "relevancia" | "avaliacao" | "nome" | "preco";
  /** yyyy-MM-dd: só quem atende nesse dia (semana configurada e data não bloqueada). */
  dia?: string;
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

export type PostTipo = "RELATO" | "CONQUISTA" | "DUVIDA";
export type ReacaoTipo = "GOSTEI" | "AJUDOU" | "PARABENS";
export type ConteudoStatus = "PUBLICADO" | "OCULTO" | "REMOVIDO";
export type DecisaoModeracao = "MANTER" | "OCULTAR" | "REMOVER";

export interface ComunidadeAutor {
  id: number;
  nome: string;
  fotoUrl?: string | null;
  /** Tipo de profissional; nulo para tutores. */
  tipo?: TipoPrestador | null;
  equipe: boolean;
}

export interface ComunidadePost {
  id: number;
  texto: string;
  tipo: PostTipo;
  status: ConteudoStatus;
  motivoModeracao?: string | null;
  criadoEm: string;
  autor: ComunidadeAutor;
  pet?: { id: number; nome: string; especie: string; fotoUrl?: string | null } | null;
  /** Nomes de arquivo; o conteúdo vem de comunidadeService.midia, com login. */
  fotos: string[];
  reacoes: Partial<Record<ReacaoTipo, number>>;
  minhaReacao?: ReacaoTipo | null;
  comentarios: number;
  meu: boolean;
  /** Guardada pelo usuário na aba "Salvos". */
  salvo: boolean;
  editadoEm?: string | null;
}

export interface ComunidadePerfil {
  autor: ComunidadeAutor;
  bio?: string | null;
  cidade?: string | null;
  /** Vazio quando o tutor preferiu não mostrar os pets. */
  pets: { id: number; nome: string; especie: string; fotoUrl?: string | null }[];
  mostrarPets: boolean;
  meu: boolean;
  /** O usuário logado segue este membro. */
  seguindo: boolean;
  seguidores: number;
}

export interface ComunidadeComentario {
  id: number;
  texto: string;
  criadoEm: string;
  autor: ComunidadeAutor;
  meu: boolean;
}

export interface ComunidadeDenuncia {
  id: number;
  motivo: string;
  criadaEm: string;
  denunciante: string;
  /** Vazio quando a denúncia é de uma conversa. */
  postId?: number | null;
  comentarioId?: number | null;
  /** Denúncia de conversa: `autor` é a pessoa denunciada e `texto` a última mensagem. */
  conversaId?: number | null;
  texto: string;
  fotos: string[];
  autor: ComunidadeAutor;
}

export interface MensagemDenunciada {
  id: number;
  autor: string;
  texto?: string | null;
  foto?: string | null;
  criadaEm: string;
}

export interface ChatConversa {
  id: number;
  tipo: "DIRETA" | "GRUPO";
  /** A outra pessoa da conversa direta; nulo nos grupos. */
  com?: ComunidadeAutor | null;
  /** Dados do grupo; nulo nas conversas diretas. */
  grupo?: ChatGrupo | null;
  previa?: string | null;
  atualizadaEm: string;
  naoLidas: number;
  /** Bloqueada: ninguém envia mensagens. Só quem bloqueou (`bloqueadaPorMim`) desbloqueia. */
  bloqueada: boolean;
  bloqueadaPorMim: boolean;
}

export interface ChatGrupo {
  nome: string;
  descricao?: string | null;
  fotoUrl?: string | null;
  /** Público aparece na busca e qualquer pessoa entra; privado só com um administrador adicionando. */
  publico: boolean;
  membros: number;
  souAdmin: boolean;
  /** Grupo "Avisos Zoop": todos participam e só a equipe envia (pelo painel do admin). */
  oficial: boolean;
}

export interface ChatGrupoResumo {
  id: number;
  nome: string;
  descricao?: string | null;
  fotoUrl?: string | null;
  membros: number;
  souMembro: boolean;
}

export interface ChatMembro {
  usuario: ComunidadeAutor;
  admin: boolean;
  eu: boolean;
}

export interface ChatMensagem {
  id: number;
  texto?: string | null;
  /** Nome do arquivo; o conteúdo vem de chatService.midia. */
  foto?: string | null;
  criadaEm: string;
  minha: boolean;
  autor: ComunidadeAutor;
}

export interface AdminResumo {
  tutores: number;
  profissionais: number;
  pets: number;
  agendamentos: number;
  agendamentosAguardando: number;
  publicacoes: number;
  denunciasPendentes: number;
}

export interface AdminUsuario {
  id: number;
  nome: string;
  email: string;
  papel: "TUTOR" | "PROFISSIONAL" | "ADMIN";
  /** Falso quando o admin desativou a conta. */
  ativo: boolean;
}

/** O que o admin corrige no cadastro de um profissional. */
export interface EditarProfissionalDto {
  nome: string;
  type: TipoPrestador;
  telefone?: string;
  descricao?: string;
  cidade: string;
  bairro?: string;
  servicos?: string;
}

export interface NovoPrestadorDto {
  type: TipoPrestador;
  nomePrestador: string;
  email: string;
  senha: string;
  telefone: string;
  servicos: string;
  descricao?: string;
  cidade: string;
  bairro: string;
  /** Só no cadastro feito pelo próprio profissional. */
  aceitouTermos?: boolean;
  /** CPF ou CNPJ; obrigatório no cadastro feito pelo próprio profissional. */
  documento?: string;
  /** Obrigatórios para veterinário e clínica no cadastro feito pelo próprio profissional. */
  crmv?: string;
  crmvUf?: string;
}

/** Assunto do aviso (a cor do ícone sai dele). */
export type NotificacaoTipo = "PEDIDO" | "REMARCACAO" | "CONFIRMACAO" | "CONCLUSAO" | "CANCELAMENTO" | "OUTRO";

export interface Notificacao {
  id: number;
  tipo: NotificacaoTipo;
  texto: string;
  /** Página do site que mostra o assunto do aviso. */
  link: string;
  criadaEm: string;
  lida: boolean;
}

export type AssinaturaStatus = "ISENTO" | "PENDENTE" | "EM_TESTE" | "ATIVA" | "ATRASADA" | "CANCELADA";

export interface Assinatura {
  status: AssinaturaStatus;
  emDia: boolean;
  /** Fim do teste grátis ou do período já pago. */
  validaAte?: string | null;
  cancelaNoFimDoPeriodo: boolean;
  /** Já existe cliente no Stripe, então o portal de pagamento pode ser aberto. */
  podeGerenciar: boolean;
  /** Falso quando o Stripe não está configurado neste ambiente. */
  cobrancaLigada: boolean;
}
