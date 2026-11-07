package pet_link.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Subscription;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import pet_link.exceptions.BadRequestException;

import java.io.IOException;
import java.util.Map;

/**
 * Única porta de saída para o Stripe. Fica isolada para o resto do sistema não depender do SDK
 * e para os testes rodarem sem rede. Sem chave configurada, a cobrança está desligada.
 */
@Slf4j
@Component
public class StripeGateway {

    /** Onde guardamos, na assinatura do Stripe, o id do usuário do Zoop. */
    static final String META_USUARIO = "usuario_id";

    public record Assinatura(String id, String clienteId, String status, Long fimDoTeste, Long fimDoPeriodo,
                             boolean cancelaNoFim, Long usuarioId) {
    }

    public record Evento(String tipo, String assinaturaId) {
    }

    private final ObjectMapper json = new ObjectMapper();

    @Value("${stripe.secret-key:}")
    private String chaveSecreta;

    @Value("${stripe.webhook-secret:}")
    private String segredoDoWebhook;

    @Value("${stripe.price-id:}")
    private String precoId;

    @Value("${stripe.trial-days:0}")
    private long diasDeTeste;

    @Value("${app.base-url:http://localhost:5173}")
    private String baseUrl;

    /** A cobrança só existe com a chave secreta e o preço configurados. */
    public boolean ativo() {
        return !chaveSecreta.isBlank() && !precoId.isBlank();
    }

    /** Cria a página de pagamento hospedada pelo Stripe e devolve o endereço dela. */
    public String criarCheckout(Long usuarioId, String email, String clienteId) {
        SessionCreateParams.SubscriptionData.Builder assinatura = SessionCreateParams.SubscriptionData.builder()
                .putMetadata(META_USUARIO, String.valueOf(usuarioId));
        if (diasDeTeste > 0) assinatura.setTrialPeriodDays(diasDeTeste);

        SessionCreateParams.Builder params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                .addLineItem(SessionCreateParams.LineItem.builder().setPrice(precoId).setQuantity(1L).build())
                .setSubscriptionData(assinatura.build())
                .setClientReferenceId(String.valueOf(usuarioId))
                .setSuccessUrl(baseUrl + "/profissional/assinatura?retorno=sucesso")
                .setCancelUrl(baseUrl + "/profissional/assinatura?retorno=cancelado");
        // Reaproveita o cliente do Stripe de quem já assinou antes; senão, o Stripe cria um com este e-mail.
        if (clienteId != null) params.setCustomer(clienteId);
        else params.setCustomerEmail(email);

        try {
            return Session.create(params.build(), opcoes()).getUrl();
        } catch (StripeException e) {
            throw falha("iniciar o pagamento", e);
        }
    }

    /** Portal do Stripe em que o cliente troca o cartão, vê faturas e cancela. */
    public String criarPortal(String clienteId) {
        try {
            return com.stripe.model.billingportal.Session.create(
                    com.stripe.param.billingportal.SessionCreateParams.builder()
                            .setCustomer(clienteId)
                            .setReturnUrl(baseUrl + "/profissional/assinatura")
                            .build(),
                    opcoes()).getUrl();
        } catch (StripeException e) {
            throw falha("abrir o portal de pagamento", e);
        }
    }

    public Assinatura buscarAssinatura(String id) {
        try {
            Subscription s = Subscription.retrieve(id, opcoes());
            Long fimDoPeriodo = s.getItems() == null || s.getItems().getData().isEmpty()
                    ? null : s.getItems().getData().get(0).getCurrentPeriodEnd();
            String usuario = s.getMetadata() == null ? null : s.getMetadata().get(META_USUARIO);
            return new Assinatura(s.getId(), s.getCustomer(), s.getStatus(), s.getTrialEnd(), fimDoPeriodo,
                    Boolean.TRUE.equals(s.getCancelAtPeriodEnd()) || s.getCancelAt() != null,
                    usuario == null ? null : Long.valueOf(usuario));
        } catch (StripeException e) {
            throw falha("consultar a assinatura", e);
        }
    }

    /** Cancela a assinatura na hora, sem esperar o fim do período: a cobrança para de existir. */
    public void cancelarAssinatura(String id) {
        try {
            Subscription.retrieve(id, opcoes()).cancel(Map.of(), opcoes());
        } catch (StripeException e) {
            throw falha("cancelar a assinatura", e);
        }
    }

    /**
     * Confere a assinatura do webhook (quem enviou foi mesmo o Stripe) e extrai o que interessa.
     *
     * @throws SignatureVerificationException se o cabeçalho não bater com o corpo recebido
     */
    public Evento validarEvento(String corpo, String cabecalhoDeAssinatura) throws SignatureVerificationException {
        if (segredoDoWebhook.isBlank()) throw new SignatureVerificationException("Webhook do Stripe não configurado.", cabecalhoDeAssinatura);
        if (cabecalhoDeAssinatura == null) throw new SignatureVerificationException("Requisição sem o cabeçalho Stripe-Signature.", "");
        Webhook.constructEvent(corpo, cabecalhoDeAssinatura, segredoDoWebhook);
        try {
            JsonNode raiz = json.readTree(corpo);
            JsonNode objeto = raiz.path("data").path("object");
            String tipo = raiz.path("type").asText();
            // Em checkout.session.* a assinatura vem em "subscription"; em customer.subscription.* o próprio objeto é ela.
            String assinaturaId = tipo.startsWith("customer.subscription.") ? objeto.path("id").asText(null) : objeto.path("subscription").asText(null);
            return new Evento(tipo, assinaturaId);
        } catch (IOException e) {
            throw new SignatureVerificationException("Corpo do webhook inválido.", cabecalhoDeAssinatura);
        }
    }

    private RequestOptions opcoes() {
        return RequestOptions.builder().setApiKey(chaveSecreta).build();
    }

    private static BadRequestException falha(String acao, StripeException e) {
        log.error("Stripe: falha ao {}: {}", acao, e.getMessage());
        return new BadRequestException("Não foi possível " + acao + " agora. Tente de novo em instantes.");
    }
}
