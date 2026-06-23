package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.UserRole;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.RolesRepository;
import pet_link.repositories.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PrestadorService {

    private final PrestadorRepository prestadorRepository;
    private final UserRepository userRepository;
    private final RolesRepository rolesRepository;

    @Transactional
    public PrestadorResponseDTO criar(PrestadorRequestDTO dto) {
        RolesEntity roleProfissional = rolesRepository.findByNome(UserRole.ROLE_PROFISSIONAL.name())
                .orElseThrow(() -> new RuntimeException("ROLE_PROFISSIONAL não encontrada"));

        Users usuario = new Users();
        usuario.setNome(dto.getNomePrestador());
        usuario.setEmail(dto.getNomePrestador().toLowerCase().replace(" ", "") + "@email.com");
        usuario.setSenha("123456");
        usuario.getRoles().add(roleProfissional);
        Users usuarioSalvo = userRepository.save(usuario);

        PrestadorModel prestador = new PrestadorModel();
        prestador.setNome(dto.getNomePrestador());
        prestador.setType(dto.getType());
        prestador.setDescricao(dto.getDescricao());
        prestador.setCidade(dto.getCidade());
        prestador.setBairro(dto.getBairro());
        prestador.setServicos(dto.getServicos());
        prestador.setAvaliacaoMedia(0.0);
        prestadorRepository.save(prestador);

        return new PrestadorResponseDTO(usuarioSalvo);
    }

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