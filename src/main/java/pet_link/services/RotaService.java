package pet_link.services;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import pet_link.dtos.PrestadorResponseDTO;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Tempo de carro até cada profissional, com o trânsito do momento (Matrix API do Mapbox, perfil driving-traffic).
 * Sem MAPBOX_TOKEN fica desligado e a busca mostra só a distância em linha reta.
 */
@Service
public class RotaService {

    private static final Logger log = LoggerFactory.getLogger(RotaService.class);
    private static final String URL =
            "https://api.mapbox.com/directions-matrix/v1/mapbox/driving-traffic/%s?sources=0&annotations=duration,distance&access_token=%s";
    /** Com trânsito o Mapbox aceita até 10 coordenadas por chamada: a origem e 9 profissionais. */
    private static final int POR_CHAMADA = 9;
    // ponytail: só os 18 mais próximos em linha reta ganham tempo (2 chamadas por busca); o resto fica com os km.
    private static final int MAXIMO = 18;
    /** O trânsito muda devagar: a mesma origem (arredondada em ~100 m) reaproveita o resultado por 5 minutos. */
    private static final long VALIDADE_MS = 5 * 60_000;

    record Rota(int minutos, double km, long expiraEm) {}

    private final RestTemplate restTemplate;
    private final Map<String, Rota> cache = new ConcurrentHashMap<>();

    @Value("${app.mapbox-token:}")
    private String token;

    public RotaService() {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(2000);
        fabrica.setReadTimeout(3000);
        this.restTemplate = new RestTemplate(fabrica);
    }

    /** Preenche tempo de carro e distância pela rua nos primeiros da lista (já ordenada por distância). */
    public void preencherTempoDeCarro(double lat, double lng, List<PrestadorResponseDTO> prestadores) {
        if (token == null || token.isBlank()) return;
        String origem = String.format(Locale.ROOT, "%.3f,%.3f", lat, lng);
        long agora = System.currentTimeMillis();
        // ponytail: limpeza simples quando cresce demais; um cache com expiração só se o volume pedir.
        if (cache.size() > 5000) cache.clear();

        List<PrestadorResponseDTO> faltando = prestadores.stream().limit(MAXIMO)
                .filter(p -> p.getLatitude() != null && p.getLongitude() != null)
                .filter(p -> {
                    Rota rota = cache.get(origem + ":" + p.getId());
                    if (rota == null || rota.expiraEm() < agora) return true;
                    aplicar(p, rota);
                    return false;
                })
                .toList();

        for (int inicio = 0; inicio < faltando.size(); inicio += POR_CHAMADA) {
            List<PrestadorResponseDTO> lote = faltando.subList(inicio, Math.min(inicio + POR_CHAMADA, faltando.size()));
            String coordenadas = String.format(Locale.ROOT, "%f,%f;", lng, lat) + lote.stream()
                    .map(p -> String.format(Locale.ROOT, "%f,%f", p.getLongitude(), p.getLatitude()))
                    .collect(Collectors.joining(";"));
            try {
                JsonNode resposta = restTemplate.getForObject(URI.create(String.format(URL, coordenadas, token)), JsonNode.class);
                preencher(resposta, lote, agora + VALIDADE_MS).forEach((id, rota) -> cache.put(origem + ":" + id, rota));
            } catch (Exception e) {
                // Só o tipo do erro: a mensagem traz a URL, que contém o token.
                log.warn("Tempo de carro indisponível ({}); a busca segue só com a distância.", e.getClass().getSimpleName());
                return;
            }
        }
    }

    /** Lê a resposta da Matrix API (durações em segundos e distâncias em metros, a partir da origem). */
    static Map<Long, Rota> preencher(JsonNode resposta, List<PrestadorResponseDTO> lote, long expiraEm) {
        Map<Long, Rota> rotas = new java.util.HashMap<>();
        if (resposta == null || !"Ok".equals(resposta.path("code").asText())) return rotas;
        JsonNode duracoes = resposta.path("durations").path(0);
        JsonNode distancias = resposta.path("distances").path(0);
        for (int i = 0; i < lote.size(); i++) {
            JsonNode segundos = duracoes.path(i + 1);
            JsonNode metros = distancias.path(i + 1);
            // null = sem rota de carro até o profissional (ex.: outra margem sem ponte); fica só a distância.
            if (!segundos.isNumber() || !metros.isNumber()) continue;
            Rota rota = new Rota(
                    (int) Math.max(1, Math.round(segundos.asDouble() / 60)),
                    Math.round(metros.asDouble() / 100.0) / 10.0,
                    expiraEm);
            aplicar(lote.get(i), rota);
            rotas.put(lote.get(i).getId(), rota);
        }
        return rotas;
    }

    private static void aplicar(PrestadorResponseDTO prestador, Rota rota) {
        prestador.setTempoCarroMin(rota.minutos());
        prestador.setDistanciaKm(rota.km());
    }
}
