package pet_link.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import pet_link.enums.PrestadorType;

@Data
public class PrestadorRequestDTO {

    @NotNull
    private Long userId;

    @NotNull
    private PrestadorType type;

    private String descricao;

    @NotBlank
    private String cidade;

    @NotBlank
    private String bairro;
}