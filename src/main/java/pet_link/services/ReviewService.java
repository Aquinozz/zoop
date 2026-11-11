package pet_link.services;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import pet_link.dtos.PaginaDTO;
import pet_link.dtos.ReviewRequestDTO;
import pet_link.dtos.ReviewResponseDTO;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.UserRole;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.AppointmentModel;
import pet_link.models.PrestadorModel;
import pet_link.models.ReviewModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.ReviewRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final PrestadorRepository prestadorRepository;
    private final AppointmentRepository appointmentRepository;
    private final NotificacaoService notificacaoService;

    private Users usuarioAtual(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    private boolean temRole(Users user, UserRole role) {
        return user.getRoles().stream().anyMatch(r -> r.getAuthority().equals(role.name()));
    }

    public ReviewResponseDTO criar(@Valid ReviewRequestDTO dto, String email) {
        log.info("Criando avaliação para prestador {}", dto.getPrestadorId());

        Users tutor = usuarioAtual(email);

        if (dto.getTutorId() != null && !dto.getTutorId().equals(tutor.getId())) {
            throw new ForbiddenException("Só é possível avaliar como o seu próprio usuário.");
        }

        AppointmentModel agendamento = appointmentRepository.findById(dto.getAgendamentoId())
                .orElseThrow(() -> new ResourceNotFoundException("Agendamento com ID " + dto.getAgendamentoId() + " não encontrado."));

        if (agendamento.getTutor() == null || !agendamento.getTutor().getId().equals(tutor.getId())) {
            throw new ForbiddenException("Você só pode avaliar consultas da sua própria conta.");
        }

        if (agendamento.getStatus() != AppointmentStatus.FINALIZADO) {
            throw new BadRequestException("Só é possível avaliar consultas concluídas. O profissional precisa confirmar que o atendimento foi realizado.");
        }

        if (reviewRepository.existsByAgendamento_Id(agendamento.getId())) {
            throw new BadRequestException("Esta consulta já foi avaliada.");
        }

        Users prestadorUsuario = userRepository.findById(dto.getPrestadorId())
                .orElseThrow(() -> new ResourceNotFoundException("Profissional com ID " + dto.getPrestadorId() + " não encontrado."));

        if (agendamento.getPrestador() == null || !agendamento.getPrestador().getId().equals(prestadorUsuario.getId())) {
            throw new BadRequestException("O profissional informado não corresponde ao atendimento desta consulta.");
        }

        if (prestadorUsuario.getId().equals(tutor.getId())) {
            throw new BadRequestException("Você não pode avaliar a si mesmo.");
        }

        PrestadorModel prestador = prestadorUsuario.getPrestador();
        if (prestador == null) {
            throw new ResourceNotFoundException("Prestador vinculado ao usuário com ID " + dto.getPrestadorId() + " não encontrado.");
        }

        ReviewModel review = new ReviewModel();
        review.setTutor(tutor);
        review.setPrestador(prestador);
        review.setAgendamento(agendamento);
        review.setNota(dto.getNota());
        review.setComentario(dto.getComentario());
        review.setDataCriacao(LocalDateTime.now());

        ReviewModel reviewSalva = reviewRepository.save(review);

        atualizarMediaPrestador(prestador);

        log.info("Review criada com sucesso. Id={}", reviewSalva.getId());
        notificacaoService.notificar(prestador.getUser(),
                tutor.getNome() + " avaliou seu atendimento com " + dto.getNota() + (dto.getNota() == 1 ? " estrela." : " estrelas."), "/profissional/avaliacoes");

        return new ReviewResponseDTO(reviewSalva);
    }

    /** Avaliações públicas de um profissional (id do usuário), mais recentes primeiro. */
    public PaginaDTO<ReviewResponseDTO> listarDoPrestador(Long prestadorUserId, int pagina, int tamanho) {
        Pageable pageable = PageRequest.of(Math.max(0, pagina), Math.min(Math.max(1, tamanho), 50),
                Sort.by(Sort.Direction.DESC, "dataCriacao"));
        return PaginaDTO.de(reviewRepository.findByPrestador_User_Id(prestadorUserId, pageable), ReviewResponseDTO::new);
    }

    public List<ReviewResponseDTO> listarTodos(String email) {
        Users current = usuarioAtual(email);

        List<ReviewModel> reviews;
        if (temRole(current, UserRole.ROLE_ADMIN)) {
            reviews = reviewRepository.findAll();
        } else if (temRole(current, UserRole.ROLE_PROFISSIONAL)) {
            reviews = reviewRepository.findByPrestador_User_Id(current.getId());
        } else if (temRole(current, UserRole.ROLE_TUTOR)) {
            reviews = reviewRepository.findByTutor_Id(current.getId());
        } else {
            throw new ForbiddenException("Usuário sem permissão para listar avaliações.");
        }

        log.info("Listando todas as avaliações");

        return reviews.stream()
                .map(ReviewResponseDTO::new)
                .toList();
    }

    /** O profissional avaliado responde em público (uma resposta, que ele pode editar). Texto vazio apaga a resposta. */
    public ReviewResponseDTO responder(Long id, String resposta, String email) {
        Users current = usuarioAtual(email);
        ReviewModel review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avaliação com ID " + id + " não encontrada."));
        if (review.getPrestador() == null || !review.getPrestador().getUser().getId().equals(current.getId())) {
            throw new ForbiddenException("Só o profissional avaliado pode responder.");
        }
        String texto = resposta == null || resposta.isBlank() ? null : resposta.strip();
        if (texto != null && texto.length() > 500) {
            throw new BadRequestException("A resposta pode ter até 500 caracteres.");
        }
        boolean primeira = review.getResposta() == null && texto != null;
        review.setResposta(texto);
        review.setRespostaEm(texto == null ? null : LocalDateTime.now());
        ReviewModel salva = reviewRepository.save(review);
        if (primeira) {
            notificacaoService.notificar(review.getTutor(),
                    review.getPrestador().getNome() + " respondeu à sua avaliação.", "/profissionais/" + current.getId());
        }
        return new ReviewResponseDTO(salva);
    }

    public void deletar(Long id, String email) {
        Users current = usuarioAtual(email);

        ReviewModel review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avaliação com ID " + id + " não encontrada."));

        boolean autor = review.getTutor() != null && review.getTutor().getId().equals(current.getId());
        if (!autor && !temRole(current, UserRole.ROLE_ADMIN)) {
            throw new ForbiddenException("Você não tem permissão para remover esta avaliação.");
        }

        PrestadorModel prestador = review.getPrestador();

        reviewRepository.delete(review);

        atualizarMediaPrestador(prestador);
        log.info("Review ID {} deletada com sucesso.", id);
    }

    private void atualizarMediaPrestador(PrestadorModel prestador) {
        double media = reviewRepository.findAverageNotaByPrestadorId(prestador.getId()).orElse(0.0);

        prestador.setAvaliacaoMedia(media);
        prestadorRepository.save(prestador);

        log.info("Média do prestador {} atualizada para {}", prestador.getId(), media);
    }
}