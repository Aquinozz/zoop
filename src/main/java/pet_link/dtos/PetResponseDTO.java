package pet_link.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pet_link.models.UserModel;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PetResponseDTO{

    private Long id;
    private String nome;
    private String especie;
    private String raca;
    private Integer idade;
    private UserModel tutor;


}
