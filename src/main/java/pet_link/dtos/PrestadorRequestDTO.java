package pet_link.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import pet_link.enums.PrestadorType;
import pet_link.models.UserModel;

@Data
public class PrestadorRequestDTO {

    @NotNull
    private UserModel user;

    @NotNull
    private PrestadorType type;

    private String descricao;

    @NotNull
    private String cidade;

    @NotNull
    private String bairro;

    @NotNull
    private Double avaliacaoMedia;



}
