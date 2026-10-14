package pet_link.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PropostaHorarioDTO {

    @NotNull
    @Schema(
            example = "20/06/2026 15:30:00",
            description = "Novo horário sugerido pelo profissional"
    )
    @JsonFormat(pattern = "dd/MM/yyyy HH:mm:ss")
    private LocalDateTime dataHora;

    @Size(max = 300, message = "use no máximo 300 caracteres")
    @Schema(example = "Imprevisto na clínica neste horário", description = "Motivo mostrado ao tutor (opcional)")
    private String motivo;
}
