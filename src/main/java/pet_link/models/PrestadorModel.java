package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.PrestadorType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Getter
@Setter
@Entity
@Table(name = "prestador_model", indexes = {
    @Index(name = "idx_prestador_lat_lng", columnList = "latitude,longitude"),
    @Index(name = "idx_prestador_avaliacao_media", columnList = "avaliacao_media")
})
public class PrestadorModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    @Enumerated(EnumType.STRING)
    private PrestadorType type;

    private String descricao;

    private String cidade;

    private String bairro;

    private String servicos;

    private String telefone;

    private Double avaliacaoMedia;

    /** Texto de exibição; é gerado a partir de `horarios` quando o profissional salva a semana. */
    @Column
    private String horarioFuncionamento;

    /** Períodos de atendimento por dia da semana (até dois por dia). Vazio = agenda ainda não configurada. */
    @ElementCollection
    @CollectionTable(name = "prestador_horarios", joinColumns = @JoinColumn(name = "prestador_id"))
    private List<HorarioDia> horarios = new ArrayList<>();

    /** Horário próprio de alguns serviços (ex.: banho e tosa só de manhã). O serviço que não aparece aqui segue `horarios`. */
    @ElementCollection
    @CollectionTable(name = "prestador_horarios_servico", joinColumns = @JoinColumn(name = "prestador_id"))
    private List<HorarioServico> horariosPorServico = new ArrayList<>();

    /** Aceita serviços diferentes no mesmo horário (o mesmo serviço, nunca). Falso: um atendimento por vez. */
    @Column(nullable = false)
    private boolean atendeServicosJuntos;

    /** Preço de alguns serviços. O serviço que não aparece aqui é "A combinar". */
    @ElementCollection
    @CollectionTable(name = "prestador_precos_servico", joinColumns = @JoinColumn(name = "prestador_id"))
    private List<PrecoServico> precos = new ArrayList<>();

    /** Menor preço da lista acima (nulo sem nenhum preço), guardado para o "a partir de" das listagens. */
    @Column(precision = 10, scale = 2)
    private BigDecimal precoMinimo;

    /** Datas em que o profissional não atende (folga, feriado, férias). */
    @ElementCollection
    @CollectionTable(name = "prestador_dias_bloqueados", joinColumns = @JoinColumn(name = "prestador_id"))
    @Column(name = "dia")
    private Set<LocalDate> diasBloqueados = new HashSet<>();

    private Double latitude;

    private Double longitude;

    private String fotoUrl;

    private String bannerUrl;

    /** Situação da mensalidade; nulo equivale a isento (profissionais anteriores à cobrança). */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private AssinaturaStatus assinaturaStatus;

    /** Fim do teste grátis ou do período já pago. */
    private LocalDateTime assinaturaValidaAte;

    /** A assinatura foi cancelada e termina em `assinaturaValidaAte`. */
    private Boolean cancelaNoFimDoPeriodo;

    private String stripeCustomerId;

    private String stripeSubscriptionId;

    /** Selo "Profissional verificado", concedido pelo admin. Nulo equivale a verdadeiro (profissionais anteriores). */
    private Boolean verificado;

    /** Antecedência mínima (horas) para o tutor cancelar ou remarcar um atendimento já confirmado. Nulo = sem prazo. */
    private Integer antecedenciaCancelamentoHoras;

    /** CPF ou CNPJ (só dígitos), informado no cadastro para a verificação. Só a equipe vê. */
    @Column(length = 14)
    private String documento;

    /** Registro no conselho, exigido de veterinários e clínicas. */
    @Column(length = 10)
    private String crmv;

    @Column(length = 2)
    private String crmvUf;

    /** Resultado da consulta do CNPJ na BrasilAPI no cadastro; nulo quando não foi possível consultar. */
    @Column(length = 40)
    private String cnpjSituacao;

    @Column(length = 200)
    private String cnpjCnae;

    @Column(length = 200)
    private String cnpjRazaoSocial;

    /** A equipe recusou o selo; o motivo é mostrado ao profissional. */
    private LocalDateTime verificacaoRecusadaEm;

    @Column(length = 300)
    private String verificacaoMotivo;

    /** Aparece na busca e aceita agendamentos e mensagens: mensalidade em dia e conta não desativada pelo admin. */
    public boolean recebeAtendimentos() {
        return AssinaturaStatus.emDia(assinaturaStatus) && (user == null || user.isEnabled());
    }

    @OneToOne
    @JoinColumn(name = "user_id", unique = true)
    private Users user;
}