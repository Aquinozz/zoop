package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pet_link.models.ArquivoModel;
import pet_link.dtos.ChatDTO;
import pet_link.services.ChatService;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Chat", description = "Conversas entre tutor e profissional")
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService service;

    @GetMapping("/conversas")
    @Operation(summary = "Conversas do usuário, da mais recente para a mais antiga")
    public List<ChatDTO.Conversa> conversas(@AuthenticationPrincipal UserDetails principal) {
        return service.conversas(principal.getUsername());
    }

    @PostMapping("/conversas")
    @Operation(summary = "Abre (ou reabre) uma conversa", description = "Tutor com um profissional; profissional com um tutor que tem agendamento com ele.")
    public ChatDTO.Conversa iniciar(@Valid @RequestBody ChatDTO.NovaConversa dto, @AuthenticationPrincipal UserDetails principal) {
        return service.iniciar(principal.getUsername(), dto.prestadorId(), dto.tutorId());
    }

    @PutMapping("/conversas/{id}/bloqueio")
    @Operation(summary = "Bloqueia ou desbloqueia a conversa", description = "Bloqueada, ninguém envia mensagens; só quem bloqueou desbloqueia.")
    public ChatDTO.Conversa definirBloqueio(@PathVariable Long id, @RequestParam boolean valor, @AuthenticationPrincipal UserDetails principal) {
        return service.definirBloqueio(principal.getUsername(), id, valor);
    }

    @GetMapping("/conversas/{id}/mensagens")
    @Operation(summary = "Mensagens da conversa", description = "Com depoisDe, só as mais novas que essa mensagem. Marca a conversa como lida.")
    public List<ChatDTO.Mensagem> mensagens(
            @PathVariable Long id,
            @RequestParam(required = false) Long depoisDe,
            @AuthenticationPrincipal UserDetails principal) {
        return service.mensagens(principal.getUsername(), id, depoisDe);
    }

    @PostMapping("/conversas/{id}/mensagens")
    @Operation(summary = "Envia texto, foto ou os dois")
    public ResponseEntity<ChatDTO.Mensagem> enviar(
            @PathVariable Long id,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) MultipartFile foto,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.enviar(principal.getUsername(), id, texto, foto));
    }

    @GetMapping("/nao-lidas")
    @Operation(summary = "Total de mensagens não lidas do usuário")
    public Map<String, Long> naoLidas(@AuthenticationPrincipal UserDetails principal) {
        return Map.of("total", service.naoLidas(principal.getUsername()));
    }

    @GetMapping("/midia/{arquivo}")
    @Operation(summary = "Foto de uma mensagem; só para os participantes da conversa")
    public ResponseEntity<byte[]> midia(@PathVariable String arquivo, @AuthenticationPrincipal UserDetails principal) {
        ArquivoModel foto = service.midia(principal.getUsername(), arquivo);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                .body(foto.getConteudo());
    }
}
