package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Aviso dentro do site. Fica como não lido enquanto `lidaEm` for nulo. */
@Getter
@Setter
@Entity
@Table(name = "notificacoes", indexes = @Index(columnList = "destinatario_id, criada_em"))
public class NotificacaoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destinatario_id", nullable = false)
    private Users destinatario;

    @Column(nullable = false, length = 300)
    private String texto;

    /** Página do site que mostra o assunto do aviso. */
    @Column(nullable = false, length = 200)
    private String link;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    private LocalDateTime lidaEm;
}
