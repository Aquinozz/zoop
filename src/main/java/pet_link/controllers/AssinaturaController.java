package pet_link.controllers;

import com.stripe.exception.SignatureVerificationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import pet_link.dtos.AssinaturaDTO;
import pet_link.services.AssinaturaService;

import java.util.Map;

@Slf4j
@RestController
@Tag(name = "Assinatura", description = "Mensalidade dos profissionais (Stripe)")
@RequiredArgsConstructor
public class AssinaturaController {

    private final AssinaturaService service;

    @GetMapping("/assinatura")
    @Operation(summary = "Situação da mensalidade do profissional autenticado")
    public AssinaturaDTO situacao(@AuthenticationPrincipal UserDetails principal) {
        return service.situacao(principal.getUsername());
    }

    @PostMapping("/assinatura/checkout")
    @Operation(summary = "Inicia o pagamento", description = "Devolve o endereço da página de pagamento do Stripe.")
    public Map<String, String> checkout(@AuthenticationPrincipal UserDetails principal) {
        return Map.of("url", service.iniciarCheckout(principal.getUsername()));
    }

    @PostMapping("/assinatura/portal")
    @Operation(summary = "Abre o portal de pagamento", description = "Cartão, faturas e cancelamento ficam no portal do Stripe.")
    public Map<String, String> portal(@AuthenticationPrincipal UserDetails principal) {
        return Map.of("url", service.abrirPortal(principal.getUsername()));
    }

    /** Chamado pelo Stripe, sem login: a autenticidade vem da assinatura no cabeçalho, conferida sobre o corpo cru. */
    @PostMapping("/stripe/webhook")
    @Operation(summary = "Webhook do Stripe")
    public ResponseEntity<Void> webhook(@RequestBody String corpo, @RequestHeader(value = "Stripe-Signature", required = false) String assinatura) {
        try {
            service.processarEvento(corpo, assinatura);
            return ResponseEntity.ok().build();
        } catch (SignatureVerificationException e) {
            log.warn("Webhook do Stripe recusado: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }
}
