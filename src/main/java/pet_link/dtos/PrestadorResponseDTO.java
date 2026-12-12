package pet_link.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.PrestadorType;
import pet_link.models.HorarioDia;
import pet_link.models.HorarioServico;
import pet_link.models.PrecoServico;
import pet_link.models.PrestadorModel;
import pet_link.models.Users;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrestadorResponseDTO {

    private Long id;
    private String nomePrestador;
    private String email;
    private String telefone;
    private Double avaliacaoMedia;
    private String servicos;
    private String descricao;
    private String cidade;
    private String bairro;
    private PrestadorType type;
    private String horarioFuncionamento;
    private Double latitude;
    private Double longitude;
    private Double distanciaKm;
    /** Minutos de carro com o trânsito do momento; só na busca por perto e com MAPBOX_TOKEN. */
    private Integer tempoCarroMin;
    private String fotoUrl;
    private String bannerUrl;
    /** Menor preço dos serviços, para o "a partir de" da busca; nulo = tudo a combinar. */
    private BigDecimal precoMinimo;
    /** Só vêm preenchidos no perfil individual (ver comDisponibilidade), não nas listagens. */
    private List<HorarioDia> horarios;
    private List<HorarioServico> horariosPorServico;
    private Boolean atendeServicosJuntos;
    /** Preço de cada serviço; o que não aparece é "A combinar". */
    private List<PrecoServico> precos;
    private List<LocalDate> diasBloqueados;
    /** Falso quando a mensalidade não está em dia: o perfil abre, mas não aceita agendamento nem mensagem. */
    private boolean disponivel = true;
    /** Selo concedido pelo admin. */
    private boolean verificado = true;
    /** Horas de antecedência para o tutor cancelar ou remarcar um atendimento confirmado; nulo = sem prazo. */
    private Integer antecedenciaCancelamentoHoras;
    /** Só é preenchido nas respostas do painel do admin. */
    private AssinaturaStatus assinaturaStatus;
    /** Dados para a equipe decidir o selo; só é preenchido nas respostas do painel do admin, nunca no perfil público. */
    private Verificacao verificacao;

    public record Verificacao(String documento, String crmv, String crmvUf, String cnpjSituacao, String cnpjCnae,
                              String cnpjRazaoSocial, LocalDateTime recusadaEm, String motivo) {
        public static Verificacao de(PrestadorModel p) {
            return new Verificacao(p.getDocumento(), p.getCrmv(), p.getCrmvUf(), p.getCnpjSituacao(), p.getCnpjCnae(),
                    p.getCnpjRazaoSocial(), p.getVerificacaoRecusadaEm(), p.getVerificacaoMotivo());
        }
    }

    public PrestadorResponseDTO(Users prestador) {
        if (prestador != null) {
            this.id = prestador.getId();
            this.nomePrestador = prestador.getNome();
            this.email = prestador.getEmail();

            if (prestador.getPrestador() != null) {
                this.avaliacaoMedia = prestador.getPrestador().getAvaliacaoMedia();
                this.telefone = prestador.getPrestador().getTelefone();
                this.servicos = prestador.getPrestador().getServicos();
                this.descricao = prestador.getPrestador().getDescricao();
                this.cidade = prestador.getPrestador().getCidade();
                this.bairro = prestador.getPrestador().getBairro();
                this.type = prestador.getPrestador().getType();
                this.horarioFuncionamento = prestador.getPrestador().getHorarioFuncionamento();
                this.latitude = prestador.getPrestador().getLatitude();
                this.longitude = prestador.getPrestador().getLongitude();
                this.fotoUrl = prestador.getPrestador().getFotoUrl();
                this.bannerUrl = prestador.getPrestador().getBannerUrl();
                this.disponivel = prestador.getPrestador().recebeAtendimentos();
                this.verificado = !Boolean.FALSE.equals(prestador.getPrestador().getVerificado());
                this.precoMinimo = prestador.getPrestador().getPrecoMinimo();
                this.antecedenciaCancelamentoHoras = prestador.getPrestador().getAntecedenciaCancelamentoHoras();
            } else {
                this.avaliacaoMedia = 0.0;
            }
        }
    }

    /**
     * Inclui a semana, o horário próprio de cada serviço, se atende serviços diferentes juntos e as datas bloqueadas de
     * hoje em diante. Precisa ser chamado dentro de uma transação.
     */
    public PrestadorResponseDTO comDisponibilidade(PrestadorModel prestador) {
        this.horarios = prestador.getHorarios().stream().sorted(Comparator.comparing(HorarioDia::getDia).thenComparing(HorarioDia::getAbre)).toList();
        this.horariosPorServico = prestador.getHorariosPorServico().stream()
                .sorted(Comparator.comparing(HorarioServico::getServico).thenComparing(HorarioServico::getDia).thenComparing(HorarioServico::getAbre))
                .toList();
        this.atendeServicosJuntos = prestador.isAtendeServicosJuntos();
        this.precos = prestador.getPrecos().stream().sorted(Comparator.comparing(PrecoServico::getServico)).toList();
        this.diasBloqueados = prestador.getDiasBloqueados().stream().filter(dia -> !dia.isBefore(LocalDate.now())).sorted().toList();
        return this;
    }

    public static PrestadorResponseDTO from(PrestadorModel prestador) {
        if (prestador == null || prestador.getUser() == null) {
            return null;
        }
        PrestadorResponseDTO dto = new PrestadorResponseDTO(prestador.getUser());
        return dto;
    }
}