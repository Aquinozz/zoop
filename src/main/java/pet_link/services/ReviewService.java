package pet_link.services;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestBody;
import pet_link.dtos.ReviewRequestDTO;
import pet_link.dtos.ReviewResponseDTO;
import pet_link.models.PrestadorModel;
import pet_link.models.ReviewModel;
import pet_link.models.Users;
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

    public ReviewResponseDTO criar(@Valid ReviewRequestDTO dto) {

        log.info("Criando avaliação para prestador {}", dto.getPrestadorId());

        Users tutor = userRepository.findById(dto.getTutorId())
                .orElseThrow(() -> new RuntimeException("Tutor não encontrado"));

        PrestadorModel prestador = prestadorRepository.findById(dto.getPrestadorId())
                .orElseThrow(() -> new RuntimeException("Prestador não encontrado"));

        ReviewModel review = new ReviewModel();
        review.setTutor(tutor);
        review.setPrestador(prestador);
        review.setNota(dto.getNota());
        review.setComentario(dto.getComentario());
        review.setDataCriacao(LocalDateTime.now());

        ReviewModel reviewSalva = reviewRepository.save(review);

        atualizarMediaPrestador(prestador);

        log.info("Review criada com sucesso. Id={}", reviewSalva.getId());


        return new ReviewResponseDTO(reviewSalva);
    }

    public List<ReviewModel> listarTodos() {
        return reviewRepository.findAll();
    }

    public void deletar(Long id) {

        ReviewModel review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Review não encontrada"));

        PrestadorModel prestador = review.getPrestador();

        reviewRepository.delete(review);

        atualizarMediaPrestador(prestador);
    }

    private void atualizarMediaPrestador(PrestadorModel prestador) {

        List<ReviewModel> reviews =
                reviewRepository.findByPrestadorId(prestador.getId());

        double media = reviews.stream()
                .mapToInt(ReviewModel::getNota)
                .average()
                .orElse(0.0);

        prestador.setAvaliacaoMedia(media);

        prestadorRepository.save(prestador);

        log.info("Média do prestador {} atualizada para {}",
                prestador.getId(), media);
    }
}