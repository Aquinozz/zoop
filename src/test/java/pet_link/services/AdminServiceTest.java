package pet_link.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import pet_link.exceptions.ForbiddenException;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.UserRepository;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PetRepository petRepository;
    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private PostRepository postRepository;
    @Mock
    private DenunciaRepository denunciaRepository;
    @Mock
    private PrestadorRepository prestadorRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private NotificacaoService notificacaoService;

    @InjectMocks
    private AdminService service;

    private Users usuario(Long id, String email, String role) {
        Users user = Users.builder().id(id).nome(email).email(email).senha("hash-antigo").roles(Set.of(new RolesEntity(role))).build();
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void redefinirSenha_gravaOHashEAvisaOUsuario() {
        Users tutor = usuario(7L, "tutor@email.com", "ROLE_TUTOR");
        when(passwordEncoder.encode("nova-senha-1")).thenReturn("hash-novo");

        service.redefinirSenha("admin@email.com", 7L, "nova-senha-1");

        assertThat(tutor.getSenha()).isEqualTo("hash-novo");
        verify(notificacaoService).notificar(eq(tutor), contains("senha foi redefinida"), anyString());
    }

    @Test
    void redefinirSenha_deOutroAdmin_eRecusada_masAPropriaPode() {
        Users outroAdmin = usuario(2L, "outro-admin@email.com", "ROLE_ADMIN");
        assertThatThrownBy(() -> service.redefinirSenha("admin@email.com", 2L, "nova-senha-1")).isInstanceOf(ForbiddenException.class);
        assertThat(outroAdmin.getSenha()).isEqualTo("hash-antigo");
        verify(passwordEncoder, never()).encode(anyString());

        Users eu = usuario(1L, "admin@email.com", "ROLE_ADMIN");
        when(passwordEncoder.encode("minha-nova-1")).thenReturn("hash-meu");
        service.redefinirSenha("admin@email.com", 1L, "minha-nova-1");
        assertThat(eu.getSenha()).isEqualTo("hash-meu");
        // Trocar a própria senha não gera aviso para si mesmo.
        verify(notificacaoService, never()).notificar(any(), anyString(), anyString());
    }
}
