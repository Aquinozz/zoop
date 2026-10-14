package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** `seguidor` acompanha as publicações de `seguido`. */
@Getter
@Setter
@Entity
@Table(name = "comunidade_seguidores", uniqueConstraints = @UniqueConstraint(columnNames = {"seguidor_id", "seguido_id"}))
public class SeguidorModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "seguidor_id", nullable = false)
    private Users seguidor;

    @ManyToOne
    @JoinColumn(name = "seguido_id", nullable = false)
    private Users seguido;
}
