package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.DecisaoModeracao;

import java.time.LocalDateTime;

/**
 * Denúncia de uma publicação, de um comentário ou de uma conversa do chat.
 * Fica pendente enquanto `resolvidaEm` for nulo.
 * As relações são LAZY: carregadas juntas, viravam um JOIN tão grande que o Postgres travava ao planejar.
 */
@Getter
@Setter
@Entity
@Table(name = "comunidade_denuncias")
public class DenunciaModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "denunciante_id", nullable = false)
    private Users denunciante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    private PostModel post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comentario_id")
    private ComentarioModel comentario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversa_id")
    private ConversaModel conversa;

    @Column(nullable = false, length = 500)
    private String motivo;

    @Column(nullable = false)
    private LocalDateTime criadaEm;

    @Enumerated(EnumType.STRING)
    private DecisaoModeracao decisao;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolvida_por_id")
    private Users resolvidaPor;

    private LocalDateTime resolvidaEm;
}
