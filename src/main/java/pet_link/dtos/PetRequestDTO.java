package pet_link.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import pet_link.models.VacinaPet;

import java.util.List;

@Data
public class PetRequestDTO {

    @NotBlank
    private String nome;

    @NotBlank
    private String especie;

    @NotBlank
    private String raca;

    @NotNull
    private Integer idade;

    @NotNull
    private Long tutorId;

    @DecimalMin(value = "0.1", message = "informe um peso válido")
    @DecimalMax(value = "150", message = "informe um peso válido")
    private Double pesoKg;

    @Size(max = 300, message = "deve ter no máximo 300 caracteres")
    private String alergias;

    @Size(max = 300, message = "deve ter no máximo 300 caracteres")
    private String medicacao;

    @Size(max = 500, message = "deve ter no máximo 500 caracteres")
    private String cuidados;

    /** Nulo mantém as vacinas como estão; lista (mesmo vazia) substitui. */
    @Valid
    @Size(max = 50, message = "no máximo 50 vacinas")
    private List<VacinaPet> vacinas;
}
