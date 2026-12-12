package pet_link.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AppointmentRequestDTO {

    @NotNull
    private Long tutorId;

    @NotNull
    private Long petId;

    @NotNull
    private Long prestadorId;


    private String servico;

    @Schema(example = "60", description = "Minutos de atendimento, só para serviço cobrado por hora (30 a 480, de 30 em 30). Sem ela, 30.")
    private Integer duracaoMinutos;


    @Min(2)
    @Max(12)
    @Schema(example = "4", description = "Repete o agendamento no mesmo dia da semana e horário por N semanas (2 a 12). Sem ele, agendamento avulso. Só vale na criação.")
    private Integer repetirSemanas;

    private Boolean atendimentoDomiciliar;

    private String enderecoAtendimento;

    private Double latitudeAtendimento;
    private Double longitudeAtendimento;

    @NotNull
    @Schema(
            example = "20/06/2026 15:30:00",
            description = "Data e hora do agendamento"
    )
    @JsonFormat(pattern = "dd/MM/yyyy HH:mm:ss")
    private LocalDateTime dataHora;
}
