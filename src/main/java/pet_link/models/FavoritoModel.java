package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Profissional (usuário) que o tutor marcou como favorito. */
@Getter
@Setter
@Entity
@Table(name = "favoritos", uniqueConstraints = @UniqueConstraint(columnNames = {"tutor_id", "prestador_id"}))
public class FavoritoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "tutor_id", nullable = false)
    private Users tutor;

    @ManyToOne
    @JoinColumn(name = "prestador_id", nullable = false)
    private Users prestador;

    @Column(nullable = false)
    private LocalDateTime criadoEm;
}
