package pet_link.dtos;

import jakarta.validation.Valid;
import pet_link.models.HorarioDia;
import pet_link.models.HorarioServico;
import pet_link.models.PrecoServico;

import java.time.LocalDate;
import java.util.List;

import lombok.Data;

@Data
public class AtualizarPrestadorDto {
    private String telefone;
    private String descricao;
    private String cidade;
    private String bairro;
    private String servicos;
    private String horarioFuncionamento;
    /** Semana de atendimento; quando enviada, substitui a anterior e gera o texto do horário. */
    @Valid
    private List<HorarioDia> horarios;
    /** Horário próprio de cada serviço; quando enviado, substitui o anterior. O serviço que não aparece segue a semana. */
    @Valid
    private List<HorarioServico> horariosPorServico;
    /** Aceita serviços diferentes no mesmo horário (o mesmo serviço, nunca). */
    private Boolean atendeServicosJuntos;

    /** Horas de antecedência para o tutor cancelar ou remarcar um atendimento confirmado; 0 tira o prazo. */
    @jakarta.validation.constraints.Min(0)
    @jakarta.validation.constraints.Max(168)
    private Integer antecedenciaCancelamentoHoras;
    /** Preço de cada serviço; quando enviado, substitui o anterior. O serviço que não aparece fica "A combinar". */
    @Valid
    private List<PrecoServico> precos;
    private List<LocalDate> diasBloqueados;
    private Double latitude;
    private Double longitude;
    private String fotoUrl;
}