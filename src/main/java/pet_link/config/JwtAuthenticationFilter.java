package pet_link.config;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.annotation.Nonnull;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.User;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import pet_link.repositories.UserRepository;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Atributo da requisição com o motivo de um token recusado, lido pelo entry point do 401. */
    public static final String ERRO_TOKEN = "zoop.erroToken";

    private final TokenProvider tokenProvider;

    /** Opcional para os testes de controller, que sobem só a camada web, sem repositórios. */
    private final ObjectProvider<UserRepository> userRepository;

    @Override
    protected void doFilterInternal(@Nonnull HttpServletRequest request,
                                    @Nonnull HttpServletResponse response,
                                    @Nonnull FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        if ((path.startsWith("/auth") && !path.equals("/auth/me")) ||
                path.startsWith("/swagger-ui") ||
                path.startsWith("/v3/api-docs")) {

            filterChain.doFilter(request, response);
            return;
        }

        String authorizationHeader = request.getHeader("Authorization");

        if (StringUtils.hasText(authorizationHeader) && authorizationHeader.startsWith("Bearer ")) {

            String token = authorizationHeader.substring(7);

            try {
                String username = tokenProvider.getUsername(token);

                // O token vale 15 min: sem esta consulta, a conta desativada ou excluída seguiria entrando até ele vencer.
                UserRepository usuarios = userRepository.getIfAvailable();
                if (username != null && usuarios != null && !usuarios.contaAtivaPorEmail(username)) {
                    log.debug("Token de conta inativa recusado em {}", request.getRequestURI());
                    request.setAttribute(ERRO_TOKEN, "Sua conta não está mais ativa. Entre novamente.");
                } else if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {

                    List<GrantedAuthority> authorities = tokenProvider.getRoles(token);

                    UserDetails userDetails = new User(username, "", authorities);

                    UsernamePasswordAuthenticationToken authenticationToken =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    authorities
                            );

                    SecurityContextHolder.getContext().setAuthentication(authenticationToken);
                }
            } catch (ExpiredJwtException e) {
                // Segue sem autenticar: rotas públicas continuam funcionando e as protegidas respondem 401.
                log.debug("Token expirado em {}", request.getRequestURI());
                request.setAttribute(ERRO_TOKEN, "Sua sessão expirou. Entre novamente.");
            } catch (JwtException | IllegalArgumentException e) {
                log.warn("Token inválido em {}: {}", request.getRequestURI(), e.getClass().getSimpleName());
                request.setAttribute(ERRO_TOKEN, "Token de acesso inválido. Entre novamente.");
            } catch (DataAccessException e) {
                // Banco sem conexão livre (sobrecarga): sem esta resposta, a exceção virava 401 e o site deslogava a pessoa.
                log.warn("Não foi possível conferir a conta de {}: {}", request.getRequestURI(), e.getMessage());
                response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"message\":\"O servidor está sobrecarregado. Tente de novo em instantes.\"}");
                return;
            }

        }

        filterChain.doFilter(request, response);
    }
}