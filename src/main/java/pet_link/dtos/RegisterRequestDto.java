package pet_link.dtos;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@ToString
@Builder
public class RegisterRequestDto {

    @NotBlank(message = "informe seu nome")
    @Size(max = 120, message = "deve ter no máximo 120 caracteres")
    private String nome;
    @NotBlank(message = "informe seu e-mail")
    @Email(message = "informe um e-mail válido")
    private String email;
    @NotBlank(message = "informe uma senha")
    @Size(min = 6, max = 72, message = "deve ter entre 6 e 72 caracteres")
    private String senha;
    @AssertTrue(message = "aceite os termos de uso e a política de privacidade")
    private boolean aceitouTermos;
}