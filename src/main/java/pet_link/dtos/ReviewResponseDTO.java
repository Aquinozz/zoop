package pet_link.dtos;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ReviewResponseDTO {

    private Long id;
    private Integer nota;
    private String comentario;
    private LocalDateTime dataCriacao;
    private Long agendamentoId;
    private String resposta;
    private LocalDateTime respostaEm;

    private Long tutorId;
    private String tutorNome;
    private String tutorFotoUrl;

    private Long prestadorId;
    private String prestadorNome;
    private String prestadorCidade;
    private String prestadorBairro;

    public ReviewResponseDTO(pet_link.models.ReviewModel review) {
        this.id = review.getId();
        this.nota = review.getNota();
        this.comentario = review.getComentario();
        this.dataCriacao = review.getDataCriacao();
        this.agendamentoId = review.getAgendamento() != null ? review.getAgendamento().getId() : null;
        this.resposta = review.getResposta();
        this.respostaEm = review.getRespostaEm();

        if (review.getTutor() != null) {
            this.tutorId = review.getTutor().getId();
            this.tutorNome = review.getTutor().getNome();
            this.tutorFotoUrl = review.getTutor().getFotoUrl();
        }

        if (review.getPrestador() != null) {
            this.prestadorId = review.getPrestador().getId();
            this.prestadorNome = review.getPrestador().getNome();
            this.prestadorCidade = review.getPrestador().getCidade();
            this.prestadorBairro = review.getPrestador().getBairro();
        }
    }
}