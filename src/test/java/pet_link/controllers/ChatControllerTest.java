package pet_link.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import pet_link.config.JwtAuthenticationFilter;
import pet_link.config.SecurityConfiguration;
import pet_link.config.TokenProvider;
import pet_link.services.ChatService;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
@Import({SecurityConfiguration.class, JwtAuthenticationFilter.class})
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TokenProvider tokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private ChatService service;

    @MockBean
    private pet_link.services.GrupoService grupoService;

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
    void visitante_naoAcessaConversasNemFotos() throws Exception {
        mockMvc.perform(get("/chat/conversas")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/chat/midia/3f2b8c1e-0000-4000-8000-000000000000.jpg")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/uploads/chat/3f2b8c1e-0000-4000-8000-000000000000.jpg")).andExpect(status().isUnauthorized());
    }

    @Test
    void admin_ficaDeForaDoChat() throws Exception {
        mockMvc.perform(get("/chat/conversas").headers(auth("admin@email.com", "ROLE_ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void profissional_listaConversasEIniciaComTutor() throws Exception {
        when(service.conversas("vet@email.com")).thenReturn(List.of());
        when(service.naoLidas("vet@email.com")).thenReturn(3L);

        mockMvc.perform(get("/chat/conversas").headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/chat/nao-lidas").headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3));
        // Iniciar conversa: a regra (só com quem tem agendamento) é do serviço; a rota aceita os dois papéis.
        mockMvc.perform(post("/chat/conversas").headers(auth("vet@email.com", "ROLE_PROFISSIONAL"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tutorId\":1}"))
                .andExpect(status().isOk());
    }
}
