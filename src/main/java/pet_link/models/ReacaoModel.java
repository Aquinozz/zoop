package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.ReacaoTipo;

@Getter
@Setter
@Entity
@Table(name = "comunidade_reacoes", uniqueConstraints = @UniqueConstraint(columnNames = {"post_id", "usuario_id"}))
public class ReacaoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "post_id", nullable = false)
    private PostModel post;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Users usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReacaoTipo tipo;
}
