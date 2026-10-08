package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.AdminDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.UserRole;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.UserRepository;

@Service
@RequiredArgsConstructor
public class AdminService {

    private static final int MAX_PAGINA = 50;

    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final AppointmentRepository appointmentRepository;
    private final PostRepository postRepository;
    private final DenunciaRepository denunciaRepository;

    @Transactional(readOnly = true)
    public AdminDTO.Resumo resumo() {
        return new AdminDTO.Resumo(
                userRepository.countByRoles_Nome(UserRole.ROLE_TUTOR.name()),
                userRepository.countByRoles_Nome(UserRole.ROLE_PROFISSIONAL.name()),
                petRepository.count(),
                appointmentRepository.count(),
                appointmentRepository.countByStatus(AppointmentStatus.AGENDADO),
                postRepository.countByStatus(ConteudoStatus.PUBLICADO),
                denunciaRepository.countByResolvidaEmIsNull());
    }

    /** Usuários por nome ou e-mail, em ordem alfabética. */
    @Transactional(readOnly = true)
    public PaginaDTO<AdminDTO.Usuario> usuarios(String q, int page, int size) {
        String termo = q == null ? "" : q.trim();
        return PaginaDTO.de(
                userRepository.findByNomeContainingIgnoreCaseOrEmailContainingIgnoreCase(termo, termo,
                        PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGINA), Sort.by("nome"))),
                AdminService::paraDTO);
    }

    private static AdminDTO.Usuario paraDTO(Users user) {
        String papel = user.getRoles().stream().map(role -> role.getNome().replace("ROLE_", "")).sorted().findFirst().orElse("");
        return new AdminDTO.Usuario(user.getId(), user.getNome(), user.getEmail(), papel);
    }
}
