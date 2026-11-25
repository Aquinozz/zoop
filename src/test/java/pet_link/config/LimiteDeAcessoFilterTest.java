package pet_link.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class LimiteDeAcessoFilterTest {

    private final LimiteDeAcessoFilter filtro = new LimiteDeAcessoFilter();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(filtro, "proxiesConfiaveis", 1);
    }

    private static MockHttpServletRequest post(String path, String encaminhado) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr("10.0.0.1");
        if (encaminhado != null) request.addHeader("X-Forwarded-For", encaminhado);
        return request;
    }

    private static MockHttpServletRequest get(String path, String encaminhado) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", encaminhado);
        return request;
    }

    private int status(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void usaOPenultimoIpDoCabecalhoIgnorandoOQueOClienteForjou() {
        assertThat(filtro.ipDoCliente(post("/auth/login", "1.1.1.1, 200.0.0.9, 10.1.1.1"))).isEqualTo("200.0.0.9");
        assertThat(filtro.ipDoCliente(post("/auth/login", "200.0.0.9, 10.1.1.1"))).isEqualTo("200.0.0.9");
    }

    @Test
    void semProxySuficienteUsaOPrimeiroESemCabecalhoUsaOEnderecoDaConexao() {
        assertThat(filtro.ipDoCliente(post("/auth/login", "172.17.0.1"))).isEqualTo("172.17.0.1");
        assertThat(filtro.ipDoCliente(post("/auth/login", null))).isEqualTo("10.0.0.1");
    }

    @Test
    void recusaOLoginDepoisDeTrintaTentativasDoMesmoIp() throws Exception {
        for (int i = 0; i < 30; i++) {
            assertThat(status(post("/auth/login", "200.0.0.9, 10.1.1.1"))).isEqualTo(200);
        }
        assertThat(status(post("/auth/login", "200.0.0.9, 10.1.1.1"))).isEqualTo(429);
        assertThat(status(post("/auth/login", "200.0.0.8, 10.1.1.1"))).isEqualTo(200);
    }

    @Test
    void recusaOCadastroDepoisDeDezContasDoMesmoIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            String path = i % 2 == 0 ? "/auth/register" : "/auth/register-profissional";
            assertThat(status(post(path, "200.0.0.9, 10.1.1.1"))).isEqualTo(200);
        }
        assertThat(status(post("/auth/register", "200.0.0.9, 10.1.1.1"))).isEqualTo(429);
    }

    @Test
    void recusaABuscaPorPertoDepoisDeTrintaChamadasPorMinutoDoMesmoIp() throws Exception {
        for (int i = 0; i < 30; i++) {
            assertThat(status(get("/prestadores/proximos", "200.0.0.9, 10.1.1.1"))).isEqualTo(200);
        }
        assertThat(status(get("/prestadores/proximos", "200.0.0.9, 10.1.1.1"))).isEqualTo(429);
        assertThat(status(get("/prestadores/proximos", "200.0.0.8, 10.1.1.1"))).isEqualTo(200);
        // As outras buscas públicas ficam de fora.
        for (int i = 0; i < 50; i++) {
            assertThat(status(get("/prestadores/busca", "200.0.0.9, 10.1.1.1"))).isEqualTo(200);
        }
    }

    @Test
    void naoLimitaOutrasRotas() throws Exception {
        for (int i = 0; i < 50; i++) {
            assertThat(status(post("/appointment", "200.0.0.9, 10.1.1.1"))).isEqualTo(200);
        }
    }
}
