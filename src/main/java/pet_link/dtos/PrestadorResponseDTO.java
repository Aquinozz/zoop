package pet_link.dtos;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pet_link.enums.PrestadorType;
import pet_link.models.UserModel;


@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrestadorResponseDTO {

    private Long id;


    private UserModel user;

    private PrestadorType type;

    private String descricao;

    private String cidade;

    private String bairro;

    private Double avaliacaoMedia;

    public PrestadorResponseDTO(Long id, UserModel user, PrestadorType type, String cidade, String bairro, Double avaliacaoMedia) {
    }
}
