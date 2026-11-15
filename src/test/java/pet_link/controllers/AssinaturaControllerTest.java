package pet_link.controllers;

import com.stripe.exception.SignatureVerificationException;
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
import pet_link.dtos.AssinaturaDTO;
import pet_link.enums.AssinaturaStatus;
import pet_link.repositories.PrestadorRepository;
import pet_link.services.AssinaturaService;
import pet_link.services.ChatService;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cobre o controller da assinatura e o bloqueio do painel (AssinaturaInterceptor) sobre outra rota de profissional. */
@WebMvcTest({AssinaturaController.class, ChatController.class})
@Import({SecurityConfiguration.class, JwtAuthenticationFilter.class})
class AssinaturaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TokenProvider tokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private AssinaturaService service;

    @MockBean
    private ChatService chatService;

    @MockBean
    private pet_link.services.GrupoService grupoService;

    @MockBean
    private PrestadorRepository prestadorRepository;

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
    void webhook_ePublico_eRecusaAssinaturaInvalida() throws Exception {
        mockMvc.perform(post("/stripe/webhook").content("{}").header("Stripe-Signature", "t=1,v1=ok"))
                .andExpect(status().isOk());
        verify(service).processarEvento("{}", "t=1,v1=ok");

        doThrow(new SignatureVerificationException("inválida", "falso")).when(service).processarEvento("{}", "falso");
        mockMvc.perform(post("/stripe/webhook").content("{}").header("Stripe-Signature", "falso"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assinatura_soParaProfissional() throws Exception {
        mockMvc.perform(get("/assinatura")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/assinatura").headers(auth("tutor@email.com", "ROLE_TUTOR"))).andExpect(status().isForbidden());
        mockMvc.perform(post("/assinatura/checkout").headers(auth("tutor@email.com", "ROLE_TUTOR"))).andExpect(status().isForbidden());
    }

    @Test
    void profissionalSemAssinatura_soAlcancaATelaDePagamento() throws Exception {
        when(prestadorRepository.findAssinaturaStatusPorEmail("vet@email.com")).thenReturn(Optional.of(AssinaturaStatus.PENDENTE));
        when(service.situacao("vet@email.com")).thenReturn(new AssinaturaDTO(AssinaturaStatus.PENDENTE, false, null, false, false, true));
        when(service.iniciarCheckout("vet@email.com")).thenReturn("https://checkout.stripe.test/c/1");

        mockMvc.perform(get("/chat/conversas").headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.message").exists());
        mockMvc.perform(get("/assinatura").headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emDia").value(false));
        mockMvc.perform(post("/assinatura/checkout").headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://checkout.stripe.test/c/1"));
    }

    @Test
    void profissionalEmDiaOuIsento_usaOPainelNormalmente() throws Exception {
        when(chatService.conversas(anyString())).thenReturn(List.of());

        when(prestadorRepository.findAssinaturaStatusPorEmail("vet@email.com")).thenReturn(Optional.of(AssinaturaStatus.EM_TESTE));
        mockMvc.perform(get("/chat/conversas").headers(auth("vet@email.com", "ROLE_PROFISSIONAL"))).andExpect(status().isOk());

        // Sem situação gravada (profissional anterior à cobrança) = isento.
        when(prestadorRepository.findAssinaturaStatusPorEmail("antigo@email.com")).thenReturn(Optional.empty());
        mockMvc.perform(get("/chat/conversas").headers(auth("antigo@email.com", "ROLE_PROFISSIONAL"))).andExpect(status().isOk());
    }

    @Test
    void tutorNaoEAfetadoPeloBloqueio() throws Exception {
        when(chatService.conversas(anyString())).thenReturn(List.of());

        mockMvc.perform(get("/chat/conversas").headers(auth("tutor@email.com", "ROLE_TUTOR"))).andExpect(status().isOk());
    }
}
