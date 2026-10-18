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
import pet_link.dtos.LoginRequestDto;
import pet_link.exceptions.TooManyRequestsException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

    @InjectMocks
    private AuthenticationService service;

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
