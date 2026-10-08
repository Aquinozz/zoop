package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pet_link.dtos.NotificacaoDTO;
import pet_link.services.NotificacaoService;

import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Notificações", description = "Avisos do usuário autenticado")
@RequestMapping("/notificacoes")
@RequiredArgsConstructor
public class NotificacaoController {

    private final NotificacaoService service;

    @GetMapping
    @Operation(summary = "As 30 notificações mais recentes do usuário")
    public List<NotificacaoDTO> listar(@AuthenticationPrincipal UserDetails principal) {
        return service.listar(principal.getUsername());
    }

    @GetMapping("/nao-lidas")
    @Operation(summary = "Quantidade de notificações não lidas")
    public Map<String, Long> naoLidas(@AuthenticationPrincipal UserDetails principal) {
        return Map.of("total", service.naoLidas(principal.getUsername()));
    }

    @PostMapping("/lidas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marca todas as notificações como lidas")
    public void marcarTodasLidas(@AuthenticationPrincipal UserDetails principal) {
        service.marcarTodasLidas(principal.getUsername());
    }
}
