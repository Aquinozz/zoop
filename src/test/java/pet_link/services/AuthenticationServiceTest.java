package pet_link.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import pet_link.config.TokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import pet_link.dtos.LoginRequestDto;
import pet_link.dtos.RegisterRequestDto;
import pet_link.exceptions.TooManyRequestsException;
import pet_link.models.RolesEntity;
import pet_link.repositories.RolesRepository;
import pet_link.repositories.UserRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RolesRepository rolesRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private GrupoService grupoService;

    @InjectMocks
    private AuthenticationService service;

    @Test
    void cadastroELoginUsamOEmailEmMinusculas() throws Exception {
        when(rolesRepository.findByNome("ROLE_TUTOR")).thenReturn(Optional.of(RolesEntity.builder().nome("ROLE_TUTOR").build()));

        service.register(new RegisterRequestDto("Ana", " Ana@Email.com ", "123456", true));
        verify(userRepository).existsByEmail("ana@email.com");
        verify(userRepository).save(argThat(user -> user.getEmail().equals("ana@email.com")));

        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("x"));
        assertThatThrownBy(() -> service.login(login("Ana@Email.com"))).isInstanceOf(BadCredentialsException.class);
        verify(authenticationManager).authenticate(argThat(token -> "ana@email.com".equals(token.getPrincipal())));
    }

    private static LoginRequestDto login(String email) {
        return new LoginRequestDto(email, "errada");
    }

    @Test
    void bloqueiaAContaDepoisDeCincoSenhasErradas() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("x"));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> service.login(login("bia@email.com"))).isInstanceOf(BadCredentialsException.class);
        }

        // A sexta nem chega a conferir a senha; maiúsculas não dão uma contagem nova.
        assertThatThrownBy(() -> service.login(login(" Bia@Email.com"))).isInstanceOf(TooManyRequestsException.class);
        verify(authenticationManager, times(5)).authenticate(any());
    }

    @Test
    void loginCertoZeraAsSenhasErradas() throws Exception {
        Authentication autenticado = mock(Authentication.class);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("x"), new BadCredentialsException("x"),
                        new BadCredentialsException("x"), new BadCredentialsException("x"))
                .thenReturn(autenticado)
                .thenThrow(new BadCredentialsException("x"));
        when(tokenProvider.gerarToken(autenticado)).thenReturn("token");

        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> service.login(login("bia@email.com"))).isInstanceOf(BadCredentialsException.class);
        }
        assertThat(service.login(login("bia@email.com")).token()).isEqualTo("token");

        // Depois do acerto a conta volta a ter cinco tentativas.
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> service.login(login("bia@email.com"))).isInstanceOf(BadCredentialsException.class);
        }
    }
}
