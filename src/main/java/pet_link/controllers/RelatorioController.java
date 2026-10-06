package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pet_link.dtos.RelatorioProfissionalDTO;
import pet_link.services.RelatorioService;

import java.time.LocalDate;

@RestController
@Tag(name = "Relatórios", description = "Relatórios consolidados do profissional autenticado")
@RequestMapping("/relatorios")
@RequiredArgsConstructor
public class RelatorioController {

    private final RelatorioService service;

    @GetMapping("/profissional")
    @Operation(summary = "Relatório do profissional no período",
            description = "Totais, taxas, serviços, série temporal, clientes e notas. Sem período, usa o mês atual; máximo de 366 dias.")
    public ResponseEntity<RelatorioProfissionalDTO> profissional(
            @Parameter(description = "Primeiro dia do período", example = "2026-10-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @Parameter(description = "Último dia do período, inclusive", example = "2026-10-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(service.profissional(principal.getUsername(), de, ate));
    }

    @GetMapping("/profissional/atendimentos.csv")
    @Operation(summary = "Exporta os atendimentos do período em CSV", description = "Uma linha por atendimento, separador ';' e UTF-8 com BOM.")
    public ResponseEntity<byte[]> atendimentosCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @AuthenticationPrincipal UserDetails principal) {
        byte[] csv = service.atendimentosCsv(principal.getUsername(), de, ate);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + service.nomeArquivoCsv(de, ate) + "\"")
                .body(csv);
    }
}
