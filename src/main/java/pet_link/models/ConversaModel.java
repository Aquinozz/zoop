package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.ConversaTipo;

import java.time.LocalDateTime;

/** Conversa direta entre duas pessoas ou grupo; quem participa está em chat_membros. */
@Getter
@Setter
@Entity
@Table(name = "chat_conversas")
public class ConversaModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConversaTipo tipo;

    /** "menorId-maiorId" nas diretas, para existir uma só por par; nula nos grupos. */
    @Column(unique = true, length = 60)
    private String chave;

    /** Nome, descrição e foto só existem nos grupos. */
    @Column(length = 80)
    private String nome;

    @Column(length = 500)
    private String descricao;

    private String fotoUrl;

    /** Grupo público aparece na busca e qualquer membro do Zoop entra; o privado só recebe quem um administrador adiciona. */
    @Column(nullable = false)
    private boolean publico;

    /** Grupo "Avisos Zoop": todos participam, só a equipe envia, ninguém sai e a lista de membros não aparece. */
    @Column(nullable = false)
    private boolean oficial;

    @Column(nullable = false)
    private LocalDateTime criadaEm;

    /** Hora da última mensagem; ordena a lista de conversas. */
    @Column(nullable = false)
    private LocalDateTime atualizadaEm;

    /** Começo da última mensagem, para a lista de conversas. */
    @Column(length = 120)
    private String previa;

    /** Quem bloqueou a conversa; enquanto houver alguém aqui, ninguém envia mensagens e só essa pessoa desbloqueia. */
    @ManyToOne
    @JoinColumn(name = "bloqueada_por_id")
    private Users bloqueadaPor;

    public boolean isGrupo() {
        return tipo == ConversaTipo.GRUPO;
    }
}
