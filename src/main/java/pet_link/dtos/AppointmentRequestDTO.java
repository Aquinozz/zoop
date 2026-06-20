package pet_link.dtos;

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

    @NotNull
    private Long servicoId;

    @NotNull
    private LocalDateTime dataHora;
}
