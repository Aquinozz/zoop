package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.PostTipo;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "comunidade_posts")
public class PostModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "autor_id", nullable = false)
    private Users autor;

    /** Pet do autor citado na publicação, por escolha dele. */
    @ManyToOne
    @JoinColumn(name = "pet_id")
    private PetModel pet;

    @Column(nullable = false, length = 2000)
    private String texto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PostTipo tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ConteudoStatus status = ConteudoStatus.PUBLICADO;

    @Column(length = 500)
    private String motivoModeracao;

    @Column(nullable = false)
    private LocalDateTime criadoEm;

    /** Preenchido quando o autor altera o texto ou o tipo depois de publicar. */
    private LocalDateTime editadoEm;

    /** Nomes dos arquivos de foto, servidos só para usuários logados. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "comunidade_post_fotos", joinColumns = @JoinColumn(name = "post_id"))
    @Column(name = "arquivo")
    @OrderColumn(name = "ordem")
    private List<String> fotos = new ArrayList<>();
}
