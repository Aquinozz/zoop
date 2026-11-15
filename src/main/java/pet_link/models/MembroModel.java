package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Participante de uma conversa. Nas diretas são sempre dois e nenhum é administrador. */
@Getter
@Setter
@Entity
@Table(name = "chat_membros", uniqueConstraints = @UniqueConstraint(columnNames = {"conversa_id", "usuario_id"}))
public class MembroModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "conversa_id", nullable = false)
    private ConversaModel conversa;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Users usuario;

    @Column(nullable = false)
    private boolean admin;

    /** Mensagens dos outros depois disso contam como não lidas. */
    @Column(nullable = false)
    private LocalDateTime leuEm;

    @Column(nullable = false)
    private LocalDateTime entrouEm;
}
