package pet_link.config;

import jakarta.annotation.Nonnull;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import pet_link.utils.LimiteDeTentativas;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;

/**
 * Freia força bruta e cadastros em massa: limita, por IP, as chamadas de login e de criação de conta.
 * O limite de senhas erradas por e-mail fica no AuthenticationService.
 */
@Slf4j
@Component
public class LimiteDeAcessoFilter extends OncePerRequestFilter {

    private static final String LOGIN = "/auth/login";
    private static final Set<String> CADASTROS = Set.of("/auth/register", "/auth/register-profissional");

    private final LimiteDeTentativas logins = new LimiteDeTentativas(30, Duration.ofMinutes(5));
    private final LimiteDeTentativas cadastros = new LimiteDeTentativas(10, Duration.ofHours(1));

    /**
     * Quantos proxies nossos acrescentam o IP de quem os chamou ao X-Forwarded-For. No Render o nginx acrescenta
     * o IP do balanceador, então o do usuário é o penúltimo; os anteriores vêm do cliente e podem ser forjados.
     */
    @Value("${app.proxies-confiaveis:1}")
    private int proxiesConfiaveis;

    @Override
    protected boolean shouldNotFilter(@Nonnull HttpServletRequest request) {
        String path = request.getRequestURI();
        return !"POST".equals(request.getMethod()) || !(LOGIN.equals(path) || CADASTROS.contains(path));
    }

    @Override
    protected void doFilterInternal(@Nonnull HttpServletRequest request,
                                    @Nonnull HttpServletResponse response,
                                    @Nonnull FilterChain filterChain) throws ServletException, IOException {
        String ip = ipDoCliente(request);
        LimiteDeTentativas limite = LOGIN.equals(request.getRequestURI()) ? logins : cadastros;
        if (limite.tentar(ip)) {
            filterChain.doFilter(request, response);
            return;
        }
        log.warn("Limite de tentativas atingido em {} pelo IP {}", request.getRequestURI(), ip);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"Muitas tentativas seguidas. Aguarde alguns minutos e tente de novo.\"}");
    }

    String ipDoCliente(HttpServletRequest request) {
        String encaminhado = request.getHeader("X-Forwarded-For");
        if (!StringUtils.hasText(encaminhado)) return request.getRemoteAddr();
        String[] ips = encaminhado.split(",");
        int indice = Math.max(0, ips.length - 1 - proxiesConfiaveis);
        return ips[indice].trim();
    }
}
