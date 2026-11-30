package pet_link.services;

import org.junit.jupiter.api.Test;
import pet_link.exceptions.BadRequestException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GoogleServiceTest {

    private static final String CLIENTE = "123.apps.googleusercontent.com";

    private static GoogleService.TokenInfo token(String aud, String iss, String email, String verificado) {
        return new GoogleService.TokenInfo(aud, iss, email, verificado, "Bianca Souza");
    }

    @Test
    void aceitaTokenDoNossoClienteComEmailVerificado() {
        GoogleService.Conta conta = GoogleService.conferir(token(CLIENTE, "https://accounts.google.com", "Bianca@Gmail.com", "true"), CLIENTE);
        assertThat(conta.email()).isEqualTo("bianca@gmail.com");
        assertThat(conta.nome()).isEqualTo("Bianca Souza");
    }

    @Test
    void recusaTokenDeOutroClienteEmissorOuEmailNaoVerificado() {
        assertThatThrownBy(() -> GoogleService.conferir(token("outro-app", "accounts.google.com", "b@gmail.com", "true"), CLIENTE))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> GoogleService.conferir(token(CLIENTE, "https://evil.example", "b@gmail.com", "true"), CLIENTE))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> GoogleService.conferir(token(CLIENTE, "accounts.google.com", "b@gmail.com", "false"), CLIENTE))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> GoogleService.conferir(null, CLIENTE)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void desligadoSemClientId() {
        assertThatThrownBy(() -> new GoogleService("").verificar("qualquer")).isInstanceOf(BadRequestException.class);
    }
}
