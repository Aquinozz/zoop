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
import pet_link.dtos.AdminDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.services.AdminService;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import({SecurityConfiguration.class, JwtAuthenticationFilter.class})
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TokenProvider tokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private AdminService service;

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
    void painel_soParaAdmin() throws Exception {
        mockMvc.perform(get("/admin/resumo")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin/resumo").headers(auth("tutor@email.com", "ROLE_TUTOR"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/usuarios").headers(auth("vet@email.com", "ROLE_PROFISSIONAL"))).andExpect(status().isForbidden());
    }

    @Test
    void admin_veResumoEUsuarios() throws Exception {
        when(service.resumo()).thenReturn(new AdminDTO.Resumo(5, 12, 7, 20, 3, 9, 1));
        when(service.usuarios("bia", 0, 20)).thenReturn(new PaginaDTO<>(List.of(new AdminDTO.Usuario(1L, "Bianca", "bianca@email.com", "TUTOR", true)), 0, 20, 1, 1));

        mockMvc.perform(get("/admin/resumo").headers(auth("admin@email.com", "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profissionais").value(12))
                .andExpect(jsonPath("$.denunciasPendentes").value(1));
        mockMvc.perform(get("/admin/usuarios").param("q", "bia").headers(auth("admin@email.com", "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].papel").value("TUTOR"));
    }

    @Test
    void redefinirSenha_soAdmin_eComSenhaValida() throws Exception {
        mockMvc.perform(put("/admin/usuarios/7/senha").headers(auth("tutor@email.com", "ROLE_TUTOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"nova-senha-1\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/admin/usuarios/7/senha").headers(auth("admin@email.com", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"123\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/admin/usuarios/7/senha").headers(auth("admin@email.com", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"nova-senha-1\"}"))
                .andExpect(status().isNoContent());
        verify(service).redefinirSenha("admin@email.com", 7L, "nova-senha-1");
    }
}
