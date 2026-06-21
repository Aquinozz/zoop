package pet_link.dtos;


import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pet_link.enums.PrestadorType;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrestadorResponseDTO {

    private Long id;
    private String nomePrestador;
    private String servicos;
    private PrestadorType type;
    private String descricao;
    private String cidade;
    private String bairro;
    private Double avaliacaoMedia;
}
