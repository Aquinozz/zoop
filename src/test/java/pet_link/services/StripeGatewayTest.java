package pet_link.services;

import com.stripe.exception.SignatureVerificationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Confere a validação do webhook com a biblioteca do Stripe de verdade (sem rede). */
class StripeGatewayTest {

    private static final String SEGREDO = "whsec_teste_local";
    private static final String CHECKOUT = "{\"id\":\"evt_1\",\"object\":\"event\",\"type\":\"checkout.session.completed\",\"data\":{\"object\":{\"id\":\"cs_1\",\"object\":\"checkout.session\",\"subscription\":\"sub_123\"}}}";
    private static final String ASSINATURA = "{\"id\":\"evt_2\",\"object\":\"event\",\"type\":\"customer.subscription.updated\",\"data\":{\"object\":{\"id\":\"sub_456\",\"object\":\"subscription\"}}}";

    private StripeGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new StripeGateway();
        ReflectionTestUtils.setField(gateway, "chaveSecreta", "sk_test_x");
        ReflectionTestUtils.setField(gateway, "precoId", "price_x");
        ReflectionTestUtils.setField(gateway, "segredoDoWebhook", SEGREDO);
    }

    private static String assinar(String corpo, String segredo, long quando) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "t=" + quando + ",v1=" + HexFormat.of().formatHex(mac.doFinal((quando + "." + corpo).getBytes(StandardCharsets.UTF_8)));
    }

    private static long agora() {
        return System.currentTimeMillis() / 1000;
    }

    @Test
    void eventoAssinadoPeloSegredoCerto_eAceitoELido() throws Exception {
        StripeGateway.Evento checkout = gateway.validarEvento(CHECKOUT, assinar(CHECKOUT, SEGREDO, agora()));
        assertThat(checkout.tipo()).isEqualTo("checkout.session.completed");
        assertThat(checkout.assinaturaId()).isEqualTo("sub_123");

        StripeGateway.Evento assinatura = gateway.validarEvento(ASSINATURA, assinar(ASSINATURA, SEGREDO, agora()));
        assertThat(assinatura.assinaturaId()).isEqualTo("sub_456");
    }

    @Test
    void corpoAlterado_segredoErradoOuEventoAntigo_saoRecusados() throws Exception {
        String valido = assinar(CHECKOUT, SEGREDO, agora());

        assertThatThrownBy(() -> gateway.validarEvento(CHECKOUT.replace("sub_123", "sub_999"), valido)).isInstanceOf(SignatureVerificationException.class);
        assertThatThrownBy(() -> gateway.validarEvento(CHECKOUT, assinar(CHECKOUT, "whsec_outro", agora()))).isInstanceOf(SignatureVerificationException.class);
        assertThatThrownBy(() -> gateway.validarEvento(CHECKOUT, assinar(CHECKOUT, SEGREDO, agora() - 3600))).isInstanceOf(SignatureVerificationException.class);
        assertThatThrownBy(() -> gateway.validarEvento(CHECKOUT, null)).isInstanceOf(SignatureVerificationException.class);
    }

    @Test
    void semSegredoConfigurado_nenhumEventoEAceito() throws Exception {
        ReflectionTestUtils.setField(gateway, "segredoDoWebhook", "");

        assertThatThrownBy(() -> gateway.validarEvento(CHECKOUT, assinar(CHECKOUT, SEGREDO, agora()))).isInstanceOf(SignatureVerificationException.class);
    }

    @Test
    void cobrancaSoFicaLigadaComChaveEPreco() {
        assertThat(gateway.ativo()).isTrue();
        ReflectionTestUtils.setField(gateway, "precoId", "");
        assertThat(gateway.ativo()).isFalse();
    }
}
