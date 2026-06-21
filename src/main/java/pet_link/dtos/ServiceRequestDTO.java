package pet_link.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ServiceRequestDTO {

    @NotBlank
    private String name;

    @NotNull
    private Double price;

    @NotNull
    private Long prestadorId;
}