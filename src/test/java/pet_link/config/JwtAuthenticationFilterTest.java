package pet_link.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import pet_link.repositories.UserRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private final TokenProvider tokenProvider = mock(TokenProvider.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<UserRepository> provider = mock(ObjectProvider.class);
    private final JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(tokenProvider, provider);

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest comToken() throws Exception {
        when(provider.getIfAvailable()).thenReturn(userRepository);
        when(tokenProvider.getUsername("t")).thenReturn("bianca@email.com");
        when(tokenProvider.getRoles("t")).thenReturn(List.of(new SimpleGrantedAuthority("ROLE_TUTOR")));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/agendamentos");
        request.addHeader("Authorization", "Bearer t");
        filtro.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        return request;
    }

    @Test
    void contaAtiva_autentica() throws Exception {
        when(userRepository.contaAtivaPorEmail("bianca@email.com")).thenReturn(true);

        comToken();

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("bianca@email.com");
    }

    @Test
    void contaDesativadaOuExcluida_naoAutenticaMesmoComTokenValido() throws Exception {
        when(userRepository.contaAtivaPorEmail("bianca@email.com")).thenReturn(false);

        MockHttpServletRequest request = comToken();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(request.getAttribute(JwtAuthenticationFilter.ERRO_TOKEN)).isEqualTo("Sua conta não está mais ativa. Entre novamente.");
    }

    @Test
    void bancoSemConexao_responde503SemDeslogar() throws Exception {
        when(provider.getIfAvailable()).thenReturn(userRepository);
        when(tokenProvider.getUsername("t")).thenReturn("bianca@email.com");
        when(userRepository.contaAtivaPorEmail("bianca@email.com"))
                .thenThrow(new DataAccessResourceFailureException("Unable to acquire JDBC Connection"));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/agendamentos");
        request.addHeader("Authorization", "Bearer t");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filtro.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(chain.getRequest()).isNull();
        assertThat(request.getAttribute(JwtAuthenticationFilter.ERRO_TOKEN)).isNull();
    }
}
