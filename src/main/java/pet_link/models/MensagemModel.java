package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "chat_mensagens", indexes = @Index(columnList = "conversa_id, id"))
public class MensagemModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "conversa_id", nullable = false)
    private ConversaModel conversa;

    @ManyToOne
    @JoinColumn(name = "autor_id", nullable = false)
    private Users autor;

    /** Pode ser nulo quando a mensagem é só uma foto. */
    @Column(length = 2000)
    private String texto;

    /** Nome do arquivo da foto, entregue só aos dois participantes. */
    private String foto;

    @Column(nullable = false)
    private LocalDateTime criadaEm;
}
