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
import pet_link.dtos.RelatorioProfissionalDTO;
import pet_link.services.RelatorioService;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RelatorioController.class)
@Import({SecurityConfiguration.class, JwtAuthenticationFilter.class})
class RelatorioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TokenProvider tokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private RelatorioService relatorioService;

    private HttpHeaders auth(String email, String... roles) {
        when(tokenProvider.getUsername(anyString())).thenReturn(email);
        when(tokenProvider.getRoles(anyString())).thenReturn(ControllerTestSupport.roles(roles));
        when(userDetailsService.loadUserByUsername(email))
                .thenReturn(ControllerTestSupport.userDetails(email, roles));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("token-de-teste");
        return headers;
    }

    private RelatorioProfissionalDTO relatorio() {
        return new RelatorioProfissionalDTO(
                new RelatorioProfissionalDTO.Periodo(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), "DIA"),
                new RelatorioProfissionalDTO.Resumo(4, 2, 1, 1, 50.0, 25.0, 1, 3, 2, 3, 4.5, 2),
                List.of(), List.of(), List.of(), List.of(), List.of());
    }

    @Test
    void relatorio_semToken_retorna401() throws Exception {
        mockMvc.perform(get("/relatorios/profissional")).andExpect(status().isUnauthorized());
    }

    @Test
    void relatorio_tutor_retorna403() throws Exception {
        mockMvc.perform(get("/relatorios/profissional").headers(auth("tutor@email.com", "ROLE_TUTOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void relatorio_profissional_retorna200ComPeriodoInformado() throws Exception {
        LocalDate de = LocalDate.of(2026, 10, 1);
        LocalDate ate = LocalDate.of(2026, 10, 31);
        when(relatorioService.profissional("vet@email.com", de, ate)).thenReturn(relatorio());

        mockMvc.perform(get("/relatorios/profissional").param("de", "2026-10-01").param("ate", "2026-10-31")
                        .headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.total").value(4))
                .andExpect(jsonPath("$.resumo.taxaCancelamento").value(25.0))
                .andExpect(jsonPath("$.periodo.granularidade").value("DIA"));

        verify(relatorioService).profissional("vet@email.com", de, ate);
    }

    @Test
    void csv_profissional_retornaArquivoParaDownload() throws Exception {
        when(relatorioService.atendimentosCsv("vet@email.com", null, null))
                .thenReturn("﻿Data;Hora\r\n".getBytes(StandardCharsets.UTF_8));
        when(relatorioService.nomeArquivoCsv(null, null)).thenReturn("atendimentos-2026-10-01-a-2026-10-31.csv");

        mockMvc.perform(get("/relatorios/profissional/atendimentos.csv").headers(auth("vet@email.com", "ROLE_PROFISSIONAL")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("attachment; filename=\"atendimentos-2026-10-01-a-2026-10-31.csv\"")))
                .andExpect(content().string(containsString("Data;Hora")));
    }

    @Test
    void csv_tutor_retorna403() throws Exception {
        mockMvc.perform(get("/relatorios/profissional/atendimentos.csv").headers(auth("tutor@email.com", "ROLE_TUTOR")))
                .andExpect(status().isForbidden());
    }
}
