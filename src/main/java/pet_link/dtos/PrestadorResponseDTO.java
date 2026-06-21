package pet_link.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pet_link.enums.PrestadorType;
import pet_link.models.PrestadorModel;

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

    public PrestadorResponseDTO(PrestadorModel prestador) {
        if (prestador != null) {
            this.id = prestador.getId();
            this.nomePrestador = prestador.getNome();
            this.servicos = prestador.getServicos();
            this.type = prestador.getType();
            this.descricao = prestador.getDescricao();
            this.cidade = prestador.getCidade();
            this.bairro = prestador.getBairro();
            this.avaliacaoMedia = prestador.getAvaliacaoMedia();
        }
    }
}