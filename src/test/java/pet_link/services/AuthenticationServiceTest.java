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

    @Mock
    private GoogleService googleService;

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

    @Test
    void loginGoogle_contaExistente_entraNelaSemCriarOutra() {
        pet_link.models.Users bianca = pet_link.models.Users.builder().id(3L).nome("Bianca").email("bianca@gmail.com").senha("hash").build();
        when(googleService.verificar("cred")).thenReturn(new GoogleService.Conta("bianca@gmail.com", "Bianca G"));
        when(userRepository.findByEmail("bianca@gmail.com")).thenReturn(Optional.of(bianca));
        when(tokenProvider.gerarToken(bianca)).thenReturn("jwt");

        assertThat(service.loginGoogle("cred", false).token()).isEqualTo("jwt");
        verify(userRepository, times(0)).save(any());
        verify(grupoService).garantirNosAvisos(bianca);
    }

    @Test
    void loginGoogle_semContaESemAceiteDosTermos_naoCria() {
        when(googleService.verificar("cred")).thenReturn(new GoogleService.Conta("novo@gmail.com", "Novo"));
        when(userRepository.findByEmail("novo@gmail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loginGoogle("cred", false)).isInstanceOf(pet_link.exceptions.ResourceNotFoundException.class);
        verify(userRepository, times(0)).save(any());
    }

    @Test
    void loginGoogle_semContaComAceite_criaTutorSemSenhaDefinida() {
        when(googleService.verificar("cred")).thenReturn(new GoogleService.Conta("novo@gmail.com", "Novo Tutor"));
        when(userRepository.findByEmail("novo@gmail.com")).thenReturn(Optional.empty());
        when(rolesRepository.findByNome("ROLE_TUTOR")).thenReturn(Optional.of(new RolesEntity("ROLE_TUTOR")));
        when(passwordEncoder.encode(any())).thenReturn("hash-aleatorio");
        when(userRepository.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
        when(tokenProvider.gerarToken(any(org.springframework.security.core.userdetails.UserDetails.class))).thenReturn("jwt");

        assertThat(service.loginGoogle("cred", true).token()).isEqualTo("jwt");
        verify(userRepository).save(argThat(u -> u.getEmail().equals("novo@gmail.com") && u.getNome().equals("Novo Tutor")
                && Boolean.FALSE.equals(u.getSenhaDefinida()) && u.getTermosAceitosEm() != null
                && u.getRoles().iterator().next().getNome().equals("ROLE_TUTOR")));
    }

    @Test
    void loginGoogle_contaDesativada_eRecusada() {
        pet_link.models.Users desativada = pet_link.models.Users.builder().id(4L).nome("X").email("x@gmail.com").senha("hash").ativo(false).build();
        when(googleService.verificar("cred")).thenReturn(new GoogleService.Conta("x@gmail.com", "X"));
        when(userRepository.findByEmail("x@gmail.com")).thenReturn(Optional.of(desativada));

        assertThatThrownBy(() -> service.loginGoogle("cred", false)).isInstanceOf(org.springframework.security.authentication.DisabledException.class);
    }
}
