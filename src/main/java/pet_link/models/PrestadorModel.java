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
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id")
    private UserModel user;

    @Enumerated(EnumType.STRING)
    private PrestadorType type;

    @Column(length = 500)
    private String descricao;

    @Column(nullable = false)
    private String cidade;

    @Column(nullable = false)
    private String bairro;

    private Double avaliacaoMedia;



}
