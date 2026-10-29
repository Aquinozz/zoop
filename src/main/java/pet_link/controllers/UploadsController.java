package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import pet_link.services.ArquivoService;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@RestController
@Tag(name = "Uploads", description = "Imagens públicas (pets, perfis e banners)")
@RequiredArgsConstructor
public class UploadsController {

    private final ArquivoService arquivoService;

    /** As pastas privadas (comunidade e chat) são barradas antes, no SecurityConfiguration. */
    @GetMapping("/uploads/**")
    @Operation(summary = "Entrega uma imagem enviada")
    public ResponseEntity<byte[]> ler(HttpServletRequest request) {
        String caminho = URLDecoder.decode(request.getRequestURI().substring(ArquivoService.PREFIXO_URL.length()), StandardCharsets.UTF_8);
        // Defesa em profundidade: as pastas privadas já são barradas no SecurityConfiguration; aqui garantimos que
        // esta rota pública nunca as entregue, mesmo que um matcher mude. Chat e comunidade usam suas rotas /midia.
        if (caminho.startsWith("comunidade/") || caminho.startsWith("chat/")) {
            return ResponseEntity.notFound().build();
        }
        return arquivoService.ler(caminho)
                .map(arquivo -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(arquivo.getContentType()))
                        // O nome muda a cada envio, então o arquivo de uma URL nunca muda.
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                        .body(arquivo.getConteudo()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
