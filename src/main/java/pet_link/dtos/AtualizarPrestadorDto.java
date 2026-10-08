package pet_link.dtos;

import jakarta.validation.Valid;
import pet_link.models.HorarioDia;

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
    private List<LocalDate> diasBloqueados;
    private Double latitude;
    private Double longitude;
    private String fotoUrl;
}