package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.PrestadorType;

@Getter
@Setter
@Entity
public class PrestadorModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    private PrestadorType type;

    private String descricao;

    private String cidade;

    private String bairro;

    private String servicos;

    private Double avaliacaoMedia;
}
