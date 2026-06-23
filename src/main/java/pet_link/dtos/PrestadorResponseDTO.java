package pet_link.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pet_link.models.Users;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrestadorResponseDTO {

    private Long id;
    private String nomePrestador;
    private String email;

    public PrestadorResponseDTO(Users prestador) {
        if (prestador != null) {
            this.id = prestador.getId();
            this.nomePrestador = prestador.getNome();
            this.email = prestador.getEmail();
        }
    }
}