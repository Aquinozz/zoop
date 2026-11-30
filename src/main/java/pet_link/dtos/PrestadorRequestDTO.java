package pet_link.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import pet_link.enums.PrestadorType;

@Data
public class PrestadorRequestDTO {

    @NotNull
    private PrestadorType type;

    @NotBlank
    private String nomePrestador;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    @Size(min = 6, max = 72, message = "deve ter entre 6 e 72 caracteres")
    private String senha;

    @NotBlank
    private String telefone;

    @NotBlank
    private String servicos;

    private String descricao;

    @NotBlank
    private String cidade;

    @NotBlank
    private String bairro;

    private Double latitude;

    private Double longitude;

    /** CPF ou CNPJ; obrigatório só no cadastro feito pelo próprio profissional. */
    private String documento;

    /** Obrigatórios para veterinário e clínica no cadastro feito pelo próprio profissional. */
    private String crmv;

    private String crmvUf;

    /** Obrigatório só no cadastro feito pelo próprio profissional; o admin não aceita termos por ele. */
    private Boolean aceitouTermos;
}