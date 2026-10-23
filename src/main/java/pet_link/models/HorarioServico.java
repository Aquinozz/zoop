package pet_link.models;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Período de atendimento de um serviço num dia da semana. Também é o formato usado na API. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class HorarioServico {

    @NotBlank
    @Column(nullable = false)
    private String servico;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DayOfWeek dia;

    @NotNull
    @JsonFormat(pattern = "HH:mm")
    @Column(nullable = false)
    private LocalTime abre;

    @NotNull
    @JsonFormat(pattern = "HH:mm")
    @Column(nullable = false)
    private LocalTime fecha;

    /** O mesmo período, sem o serviço (para usar as regras da semana de atendimento). */
    public HorarioDia periodo() {
        return new HorarioDia(dia, abre, fecha);
    }
}
