package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.UserRole;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.FavoritoModel;
import pet_link.models.Users;
import pet_link.repositories.FavoritoRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.List;

/** Favoritos do tutor: atalho para os profissionais com quem ele quer voltar a agendar. */
@Service
@RequiredArgsConstructor
public class FavoritoService {

    private final FavoritoRepository repository;
    private final UserRepository userRepository;

    private Users usuario(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    @Transactional(readOnly = true)
    public List<PrestadorResponseDTO> listar(String email) {
        return repository.findByTutor_IdOrderByCriadoEmDesc(usuario(email).getId()).stream()
                .map(FavoritoModel::getPrestador)
                .filter(p -> p.getPrestador() != null && !Boolean.FALSE.equals(p.getAtivo()))
                .map(PrestadorResponseDTO::new)
                .toList();
    }

    /** Idempotente: favoritar duas vezes não duplica. */
    @Transactional
    public void favoritar(Long prestadorUserId, String email) {
        Users tutor = usuario(email);
        if (repository.findByTutor_IdAndPrestador_Id(tutor.getId(), prestadorUserId).isPresent()) return;
        Users prestador = userRepository.findById(prestadorUserId)
                .filter(u -> u.getPrestador() != null && u.getRoles().stream().anyMatch(r -> r.getAuthority().equals(UserRole.ROLE_PROFISSIONAL.name())))
                .orElseThrow(() -> new ResourceNotFoundException("Profissional com ID " + prestadorUserId + " não foi encontrado."));
        FavoritoModel favorito = new FavoritoModel();
        favorito.setTutor(tutor);
        favorito.setPrestador(prestador);
        favorito.setCriadoEm(LocalDateTime.now());
        repository.save(favorito);
    }

    @Transactional
    public void desfavoritar(Long prestadorUserId, String email) {
        repository.findByTutor_IdAndPrestador_Id(usuario(email).getId(), prestadorUserId).ifPresent(repository::delete);
    }
}
