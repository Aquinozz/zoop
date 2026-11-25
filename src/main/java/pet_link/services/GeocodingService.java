package pet_link.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;

@Service
public class GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingService.class);
    private static final String NOMINATIM_URL =
            "https://nominatim.openstreetmap.org/search?q=%s&format=json&limit=1";

    private final RestTemplate restTemplate;

    public GeocodingService() {
        // Sem tempo limite, um Nominatim lento prende a conexão do banco no cadastro de profissional (que roda numa transação).
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(2000);
        fabrica.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(fabrica);
        // O Nominatim recusa (403) clientes sem identificação, como o User-Agent padrão do Java.
        this.restTemplate.getInterceptors().add((request, body, execution) -> {
            request.getHeaders().set("User-Agent", "Zoop/1.0 (+https://github.com/Aquinozz/zoop)");
            return execution.execute(request, body);
        });
    }

    public Optional<double[]> geocode(String cidade, String bairro) {
        try {
            String query = (bairro != null ? bairro + ", " : "") + cidade + ", Brasil";
            String url = String.format(NOMINATIM_URL, java.net.URLEncoder.encode(query, "UTF-8"));

            // URI pronta: passar a String faria o RestTemplate codificar o endereço uma segunda vez.
            NominatimResponse[] results = restTemplate.getForObject(java.net.URI.create(url), NominatimResponse[].class);

            if (results != null && results.length > 0) {
                double lat = Double.parseDouble(results[0].lat);
                double lon = Double.parseDouble(results[0].lon);
                log.info("Geocoded '{}' -> lat={}, lng={}", query, lat, lon);
                return Optional.of(new double[]{lat, lon});
            }

            log.warn("No geocoding results for '{}'", query);
        } catch (Exception e) {
            log.error("Geocoding error for cidade={}, bairro={}: {}", cidade, bairro, e.getMessage());
        }
        return Optional.empty();
    }

    @SuppressWarnings("unused")
    private static class NominatimResponse {
        public String lat;
        public String lon;
    }
}
