package pet_link.utils;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class LimiteDeTentativasTest {

    private final AtomicReference<Instant> agora = new AtomicReference<>(Instant.parse("2026-10-18T12:00:00Z"));
    private final LimiteDeTentativas limite = new LimiteDeTentativas(3, Duration.ofMinutes(5), agora::get);

    @Test
    void aceitaAteOMaximoERecusaDepois() {
        assertThat(limite.tentar("ip")).isTrue();
        assertThat(limite.tentar("ip")).isTrue();
        assertThat(limite.tentar("ip")).isTrue();
        assertThat(limite.tentar("ip")).isFalse();
    }

    @Test
    void cadaChaveTemSuaContagem() {
        limite.tentar("a");
        limite.tentar("a");
        limite.tentar("a");
        assertThat(limite.tentar("a")).isFalse();
        assertThat(limite.tentar("b")).isTrue();
    }

    @Test
    void zeraQuandoAJanelaVence() {
        limite.registrar("ip");
        limite.registrar("ip");
        limite.registrar("ip");
        assertThat(limite.esgotado("ip")).isTrue();

        agora.set(agora.get().plus(Duration.ofMinutes(5)));

        assertThat(limite.esgotado("ip")).isFalse();
        assertThat(limite.tentar("ip")).isTrue();
    }

    @Test
    void esgotadoNaoContaTentativaELimparEsquece() {
        limite.registrar("conta");
        limite.registrar("conta");
        assertThat(limite.esgotado("conta")).isFalse();
        assertThat(limite.esgotado("conta")).isFalse();

        limite.registrar("conta");
        assertThat(limite.esgotado("conta")).isTrue();

        limite.limpar("conta");
        assertThat(limite.esgotado("conta")).isFalse();
    }
}
