package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Conversa entre um tutor e um profissional; existe no máximo uma por par. */
@Getter
@Setter
@Entity
@Table(name = "chat_conversas", uniqueConstraints = @UniqueConstraint(columnNames = {"tutor_id", "prestador_id"}))
public class ConversaModel {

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
    private LocalDateTime criadaEm;

    /** Hora da última mensagem; ordena a lista de conversas. */
    @Column(nullable = false)
    private LocalDateTime atualizadaEm;

    /** Começo da última mensagem, para a lista de conversas. */
    @Column(length = 120)
    private String previa;

    /** Até quando cada lado leu; mensagens do outro depois disso contam como não lidas. */
    @Column(nullable = false)
    private LocalDateTime tutorLeuEm;

    @Column(nullable = false)
    private LocalDateTime prestadorLeuEm;

    /** Quem bloqueou a conversa; enquanto houver alguém aqui, ninguém envia mensagens e só essa pessoa desbloqueia. */
    @ManyToOne
    @JoinColumn(name = "bloqueada_por_id")
    private Users bloqueadaPor;
}
