package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.UserRole;
import pet_link.models.Users;
import pet_link.repositories.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PrestadorService {

    private final UserRepository userRepository;

    public PrestadorResponseDTO buscarPorId(Long id) {
        Users profissional = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Profissional não encontrado"));

        boolean ehProfissional = profissional.getRoles().stream()
                .anyMatch(role -> role.getAuthority().equals(UserRole.ROLE_PROFISSIONAL.name()));

        if (!ehProfissional) {
            throw new RuntimeException("Este usuário não é um profissional cadastrado");
        }

        return new PrestadorResponseDTO(profissional);
    }

    public List<PrestadorResponseDTO> listarTodosProfissionais() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRoles().stream()
                        .anyMatch(role -> role.getAuthority().equals(UserRole.ROLE_PROFISSIONAL.name())))
                .map(PrestadorResponseDTO::new)
                .toList();
    }
}