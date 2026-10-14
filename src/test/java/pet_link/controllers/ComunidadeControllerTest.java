package pet_link.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import pet_link.config.JwtAuthenticationFilter;
import pet_link.config.SecurityConfiguration;
import pet_link.config.TokenProvider;
import pet_link.dtos.PaginaDTO;
import pet_link.services.ComunidadeService;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ComunidadeController.class)
@Import({SecurityConfiguration.class, JwtAuthenticationFilter.class})
class ComunidadeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TokenProvider tokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private ComunidadeService service;

    private HttpHeaders auth(String email, String... roles) {
        when(tokenProvider.getUsername(anyString())).thenReturn(email);
        when(tokenProvider.getRoles(anyString())).thenReturn(ControllerTestSupport.roles(roles));
        when(userDetailsService.loadUserByUsername(email))
                .thenReturn(ControllerTestSupport.userDetails(email, roles));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("token-de-teste");
        return headers;
    }

    @Test
    void visitante_naoLeFeedNemBaixaFoto() throws Exception {
        mockMvc.perform(get("/comunidade/posts")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/comunidade/midia/3f2b8c1e-0000-4000-8000-000000000000.jpg")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/uploads/comunidade/3f2b8c1e-0000-4000-8000-000000000000.jpg")).andExpect(status().isUnauthorized());
    }

    @Test
    void fotosDaComunidade_naoSaemPeloCaminhoPublicoNemParaLogados() throws Exception {
        mockMvc.perform(get("/uploads/comunidade/3f2b8c1e-0000-4000-8000-000000000000.jpg")
                        .headers(auth("tutor@email.com", "ROLE_TUTOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void feed_logado_retorna200() throws Exception {
        when(service.listar("tutor@email.com", new pet_link.dtos.ComunidadeDTO.Filtro(null, false, null, null, false, false), 0, 10)).thenReturn(new PaginaDTO<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/comunidade/posts").headers(auth("tutor@email.com", "ROLE_TUTOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void moderacao_soParaAdmin() throws Exception {
        mockMvc.perform(get("/comunidade/moderacao/denuncias").headers(auth("tutor@email.com", "ROLE_TUTOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/comunidade/moderacao/denuncias").headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isForbidden());

        when(service.filaDeModeracao()).thenReturn(List.of());
        mockMvc.perform(get("/comunidade/moderacao/denuncias").headers(auth("admin@email.com", "ROLE_ADMIN")))
                .andExpect(status().isOk());
    }
}
