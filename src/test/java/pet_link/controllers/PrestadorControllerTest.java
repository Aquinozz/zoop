package pet_link.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import pet_link.config.JwtAuthenticationFilter;
import pet_link.config.SecurityConfiguration;
import pet_link.config.TokenProvider;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.services.AppointmentService;
import pet_link.services.ReviewService;
import pet_link.services.PrestadorService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PrestadorController.class)
@Import({SecurityConfiguration.class, JwtAuthenticationFilter.class})
class PrestadorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TokenProvider tokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private PrestadorService prestadorService;

    @MockBean
    private AppointmentService appointmentService;

    @MockBean
    private ReviewService reviewService;

    private HttpHeaders auth(String email, String... roles) {
        when(tokenProvider.getUsername(anyString())).thenReturn(email);
        when(tokenProvider.getRoles(anyString())).thenReturn(ControllerTestSupport.roles(roles));
        when(userDetailsService.loadUserByUsername(email))
                .thenReturn(ControllerTestSupport.userDetails(email, roles));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("token-de-teste");
        return headers;
    }

    private MockMultipartFile arquivo() {
        return new MockMultipartFile("file", "foto.jpg", "image/jpeg", "imagem".getBytes());
    }

    @Test
    void listar_semToken_retorna200Publico() throws Exception {
        when(prestadorService.listarTodosProfissionais()).thenReturn(java.util.List.of());

        mockMvc.perform(get("/prestadores"))
                .andExpect(status().isOk());
    }

    @Test
    void uploadFoto_semToken_retorna401() throws Exception {
        mockMvc.perform(multipart("/prestadores/upload-foto").file(arquivo()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadFoto_profissional_retorna200() throws Exception {
        when(prestadorService.uploadFoto(anyString(), any())).thenReturn(new PrestadorResponseDTO());

        mockMvc.perform(multipart("/prestadores/upload-foto")
                        .file(arquivo())
                        .headers(auth("prof@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isOk());
    }

    @Test
    void uploadFoto_tutor_retorna403() throws Exception {
        mockMvc.perform(multipart("/prestadores/upload-foto")
                        .file(arquivo())
                        .headers(auth("tutor@email.com", "ROLE_TUTOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void atualizarMeuPerfil_tutor_retorna403() throws Exception {
        mockMvc.perform(patch("/prestadores/meu-perfil")
                        .headers(auth("tutor@email.com", "ROLE_TUTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telefone\":\"71 99999-9999\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void atualizarMeuPerfil_profissional_retorna200() throws Exception {
        when(prestadorService.atualizarPerfil(any(), eq("prof@email.com")))
                .thenReturn(new PrestadorResponseDTO());

        mockMvc.perform(patch("/prestadores/meu-perfil")
                        .headers(auth("prof@email.com", "ROLE_PROFISSIONAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telefone\":\"71 99999-9999\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void criarPrestador_tutor_retorna403() throws Exception {
        mockMvc.perform(post("/prestadores")
                        .headers(auth("tutor@email.com", "ROLE_TUTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nomePrestador\":\"Pet Shop X\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void criarPrestador_admin_retorna201() throws Exception {
        when(prestadorService.criar(any())).thenReturn(new PrestadorResponseDTO());

        mockMvc.perform(post("/prestadores")
                        .headers(auth("admin@email.com", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"PETSHOP\",\"nomePrestador\":\"Pet Shop X\",\"email\":\"x@x.com\",\"senha\":\"123456\",\"telefone\":\"71 99999-9999\",\"servicos\":\"Banho e Tosa\",\"cidade\":\"Salvador\",\"bairro\":\"Barra\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void horariosOcupados_ehPublicoERetornaLista() throws Exception {
        when(appointmentService.horariosOcupados(1L, java.time.LocalDate.of(2026, 10, 12), null)).thenReturn(java.util.List.of("09:00", "14:30"));

        mockMvc.perform(get("/prestadores/1/horarios-ocupados").param("data", "2026-10-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("09:00"))
                .andExpect(jsonPath("$[1]").value("14:30"));
    }

    @Test
    void horariosConfirmados_ehPublicoERetornaLista() throws Exception {
        when(appointmentService.horariosConfirmados(1L, java.time.LocalDate.of(2026, 10, 12), null)).thenReturn(java.util.List.of("10:00"));

        mockMvc.perform(get("/prestadores/1/horarios-confirmados").param("data", "2026-10-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("10:00"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void horariosOcupados_repassaOServicoEscolhido() throws Exception {
        when(appointmentService.horariosOcupados(1L, java.time.LocalDate.of(2026, 10, 12), "Banho e Tosa")).thenReturn(java.util.List.of("10:00"));

        mockMvc.perform(get("/prestadores/1/horarios-ocupados").param("data", "2026-10-12").param("servico", "Banho e Tosa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("10:00"));
    }
}
