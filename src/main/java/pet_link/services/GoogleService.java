package pet_link.services;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import pet_link.exceptions.BadRequestException;

import java.util.Locale;
import java.util.Set;

/** Confere o token (ID token) que o botão "Continuar com o Google" entrega ao navegador. */
@Slf4j
@Service
public class GoogleService {

    private static final Set<String> EMISSORES = Set.of("accounts.google.com", "https://accounts.google.com");

    private final RestTemplate restTemplate;
    private final String clientId;

    public GoogleService(@Value("${app.google-client-id:}") String clientId) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(3000);
        fabrica.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(fabrica);
        this.clientId = clientId == null ? "" : clientId.trim();
    }

    public String clientId() {
        return clientId;
    }

    public record Conta(String email, String nome) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenInfo(String aud, String iss, String email, @JsonProperty("email_verified") String emailVerificado, String name) {
    }

    /**
     * O Google confere a assinatura e a validade; aqui conferimos que o token foi emitido para o nosso cliente e que o
     * e-mail foi verificado pelo Google (sem isso, alguém poderia entrar na conta de outra pessoa com o mesmo e-mail).
     */
    // ponytail: uma chamada ao tokeninfo por login; validar a assinatura localmente com as chaves do Google se o volume crescer.
    public Conta verificar(String credencial) {
        if (clientId.isEmpty()) throw new BadRequestException("O login com Google não está disponível.");
        if (credencial == null || credencial.isBlank()) throw new BadRequestException("Login com Google inválido.");
        TokenInfo info;
        try {
            info = restTemplate.getForObject(UriComponentsBuilder.fromUriString("https://oauth2.googleapis.com/tokeninfo")
                    .queryParam("id_token", credencial).build().toUri(), TokenInfo.class);
        } catch (HttpClientErrorException e) {
            throw new BadRequestException("Login com Google inválido ou expirado. Tente de novo.");
        } catch (RuntimeException e) {
            log.warn("Não foi possível falar com o Google: {}", e.getMessage());
            throw new BadRequestException("Não foi possível falar com o Google agora. Tente de novo ou entre com a senha.");
        }
        return conferir(info, clientId);
    }

    static Conta conferir(TokenInfo info, String clientId) {
        if (info == null || !clientId.equals(info.aud()) || !EMISSORES.contains(info.iss())
                || info.email() == null || !"true".equals(info.emailVerificado())) {
            throw new BadRequestException("Login com Google inválido.");
        }
        String email = info.email().trim().toLowerCase(Locale.ROOT);
        String nome = info.name() == null || info.name().isBlank() ? email.substring(0, email.indexOf('@')) : info.name().trim();
        return new Conta(email, nome.length() > 120 ? nome.substring(0, 120) : nome);
    }
}
