package pet_link.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfiguration {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers ->
                        headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::disable)
                )
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            Object motivo = request.getAttribute(JwtAuthenticationFilter.ERRO_TOKEN);
                            String mensagem = motivo != null ? motivo.toString() : "Faça login para continuar.";
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write("{\"message\":\"" + mensagem + "\"}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                response.setStatus(HttpStatus.FORBIDDEN.value())
                        )
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/favicon.ico").permitAll()
                        .requestMatchers("/h2-console/**").hasRole("ADMIN")
                        .requestMatchers("/swagger-ui/**").hasRole("ADMIN")
                        .requestMatchers("/v3/api-docs/**").hasRole("ADMIN")
                        // Fotos da comunidade e do chat só saem pelas rotas /midia, com login.
                        .requestMatchers("/uploads/comunidade/**", "/uploads/chat/**").denyAll()
                        .requestMatchers("/uploads/**").permitAll()

                        .requestMatchers(HttpMethod.POST, "/auth/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/me").authenticated()

                        .requestMatchers(HttpMethod.POST, "/users").permitAll()

                        .requestMatchers(HttpMethod.GET, "/prestadores/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/prestadores/upload-foto").hasRole("PROFISSIONAL")
                        .requestMatchers(HttpMethod.POST, "/prestadores/upload-banner").hasRole("PROFISSIONAL")
                        .requestMatchers(HttpMethod.DELETE, "/prestadores/banner").hasRole("PROFISSIONAL")
                        .requestMatchers(HttpMethod.POST, "/prestadores/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/prestadores/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/prestadores/meu-perfil").hasRole("PROFISSIONAL")

                        .requestMatchers("/pets/**").hasAnyRole("TUTOR", "ADMIN")

                        .requestMatchers("/appointment/**")
                        .hasAnyRole("PROFISSIONAL", "TUTOR", "ADMIN")

                        .requestMatchers("/reviews/**")
                        .hasAnyRole("TUTOR", "PROFISSIONAL", "ADMIN")

                        .requestMatchers("/relatorios/**").hasRole("PROFISSIONAL")

                        .requestMatchers("/dados/**").hasRole("ADMIN")
                        .requestMatchers("/admin/**").hasRole("ADMIN")

                        // O webhook é público: a autenticidade vem da assinatura do Stripe, conferida no controller.
                        .requestMatchers(HttpMethod.POST, "/stripe/webhook").permitAll()
                        .requestMatchers("/assinatura/**").hasRole("PROFISSIONAL")

                        .requestMatchers("/comunidade/moderacao/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.POST, "/chat/conversas").hasRole("TUTOR")
                        .requestMatchers("/chat/**").hasAnyRole("TUTOR", "PROFISSIONAL")

                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration)
            throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
