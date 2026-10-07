package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.DecisaoModeracao;

import java.time.LocalDateTime;

/** Denúncia de uma publicação ou de um comentário. Fica pendente enquanto `resolvidaEm` for nulo. */
@Getter
@Setter
@Entity
@Table(name = "comunidade_denuncias")
public class DenunciaModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "denunciante_id", nullable = false)
    private Users denunciante;

    @ManyToOne
    @JoinColumn(name = "post_id")
    private PostModel post;

    @ManyToOne
    @JoinColumn(name = "comentario_id")
    private ComentarioModel comentario;

    @Column(nullable = false, length = 500)
    private String motivo;

    @Column(nullable = false)
    private LocalDateTime criadaEm;

    @Enumerated(EnumType.STRING)
    private DecisaoModeracao decisao;

    @ManyToOne
    @JoinColumn(name = "resolvida_por_id")
    private Users resolvidaPor;

    private LocalDateTime resolvidaEm;
}
