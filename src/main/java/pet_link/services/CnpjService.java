package pet_link.services;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.util.Optional;

/** Consulta pública de CNPJ (BrasilAPI, sem chave). Se a API não responder, o cadastro segue e a equipe confere à mão. */
@Slf4j
@Service
public class CnpjService {

    private final RestTemplate restTemplate;

    public CnpjService() {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(3000);
        fabrica.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(fabrica);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Dados(
            @JsonProperty("razao_social") String razaoSocial,
            @JsonProperty("descricao_situacao_cadastral") String situacao,
            @JsonProperty("cnae_fiscal") Long cnae,
            @JsonProperty("cnae_fiscal_descricao") String cnaeDescricao) {

        public boolean ativo() {
            return "ATIVA".equalsIgnoreCase(situacao);
        }

        public String cnaeTexto() {
            if (cnae == null) return null;
            String texto = cnae + (cnaeDescricao == null ? "" : " " + cnaeDescricao);
            return texto.length() > 200 ? texto.substring(0, 200) : texto;
        }
    }

    /** Vazio quando a consulta falhou. Um CNPJ que a Receita não conhece vem com situação "INEXISTENTE". */
    public Optional<Dados> consultar(String cnpj) {
        try {
            return Optional.ofNullable(restTemplate.getForObject(URI.create("https://brasilapi.com.br/api/cnpj/v1/" + cnpj), Dados.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.of(new Dados(null, "INEXISTENTE", null, null));
        } catch (Exception e) {
            log.warn("Não foi possível consultar o CNPJ na BrasilAPI: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
