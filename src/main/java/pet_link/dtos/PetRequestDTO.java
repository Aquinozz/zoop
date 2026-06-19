package pet_link.dtos;

import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import pet_link.models.UserModel;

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
}
