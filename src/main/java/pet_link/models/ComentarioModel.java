package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.ConteudoStatus;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "comunidade_comentarios")
public class ComentarioModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "post_id", nullable = false)
    private PostModel post;

    @ManyToOne
    @JoinColumn(name = "autor_id", nullable = false)
    private Users autor;

    @Column(nullable = false, length = 1000)
    private String texto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ConteudoStatus status = ConteudoStatus.PUBLICADO;

    @Column(nullable = false)
    private LocalDateTime criadoEm;
}
