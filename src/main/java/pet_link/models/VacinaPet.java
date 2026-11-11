package pet_link.models;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** Vacina aplicada no pet, com a data. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class VacinaPet {

    @NotBlank
    @Size(max = 120)
    @Column(nullable = false, length = 120)
    private String nome;

    @NotNull
    @PastOrPresent
    @Column(nullable = false)
    private LocalDate data;
}
