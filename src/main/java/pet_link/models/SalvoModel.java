package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Publicação guardada por um membro para ler depois. */
@Getter
@Setter
@Entity
@Table(name = "comunidade_salvos", uniqueConstraints = @UniqueConstraint(columnNames = {"post_id", "usuario_id"}))
public class SalvoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "post_id", nullable = false)
    private PostModel post;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Users usuario;
}
