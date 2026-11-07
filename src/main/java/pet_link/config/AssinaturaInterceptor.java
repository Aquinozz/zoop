package pet_link.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pet_link.enums.AssinaturaStatus;
import pet_link.repositories.PrestadorRepository;

import java.io.IOException;
import java.util.List;

/**
 * Painel bloqueado: profissional com a mensalidade em atraso (ou que ainda não assinou) só alcança
 * a própria conta, a assinatura e as notificações. O resto responde 402.
 */
@Configuration
@RequiredArgsConstructor
public class AssinaturaInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private static final List<String> LIBERADOS = List.of("/auth/", "/assinatura", "/stripe/", "/usuarios/me/renovar-token", "/usuarios/me/excluir", "/notificacoes", "/error");

    /** Opcional para os testes de controller, que sobem só a camada web, sem repositórios. */
    private final ObjectProvider<PrestadorRepository> prestadorRepository;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream().noneMatch(a -> "ROLE_PROFISSIONAL".equals(a.getAuthority()))) return true;
        String path = request.getRequestURI();
        if (LIBERADOS.stream().anyMatch(path::startsWith)) return true;

        PrestadorRepository repository = prestadorRepository.getIfAvailable();
        if (repository == null) return true;
        AssinaturaStatus status = repository.findAssinaturaStatusPorEmail(auth.getName()).orElse(null);
        if (AssinaturaStatus.emDia(status)) return true;

        response.setStatus(HttpStatus.PAYMENT_REQUIRED.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"Sua mensalidade não está em dia. Regularize o pagamento para voltar a usar o painel.\"}");
        return false;
    }
}
