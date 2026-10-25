package pet_link.models;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Preço de um serviço do profissional, em reais. Serviço sem preço aparece como "A combinar". Também é o formato da API. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class PrecoServico {

    @NotBlank
    @Column(nullable = false)
    private String servico;

    @NotNull
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal preco;
}
