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
import pet_link.services.GrupoService;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Chat", description = "Conversas diretas e grupos")
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService service;
    private final GrupoService grupoService;

    @GetMapping("/conversas")
    @Operation(summary = "Conversas do usuário, da mais recente para a mais antiga")
    public List<ChatDTO.Conversa> conversas(@AuthenticationPrincipal UserDetails principal) {
        return service.conversas(principal.getUsername());
    }

    @PostMapping("/conversas")
    @Operation(summary = "Abre (ou reabre) uma conversa direta",
            description = "Tutor com profissional que está atendendo; profissional só com tutor que tem agendamento com ele; entre tutores e entre profissionais, livre.")
    public ChatDTO.Conversa iniciar(@Valid @RequestBody ChatDTO.NovaConversa dto, @AuthenticationPrincipal UserDetails principal) {
        return service.iniciar(principal.getUsername(), dto.alvo());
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

    @GetMapping("/grupos")
    @Operation(summary = "Busca grupos públicos pelo nome")
    public List<ChatDTO.GrupoResumo> buscarGrupos(@RequestParam(required = false) String q, @AuthenticationPrincipal UserDetails principal) {
        return grupoService.buscar(principal.getUsername(), q);
    }

    @PostMapping("/grupos")
    @Operation(summary = "Cria um grupo; quem cria é administrador")
    public ResponseEntity<ChatDTO.Conversa> criarGrupo(@Valid @RequestBody ChatDTO.DadosGrupo dto, @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(grupoService.criar(principal.getUsername(), dto));
    }

    @PutMapping("/grupos/{id}")
    @Operation(summary = "Edita nome, descrição e visibilidade (administradores)")
    public ChatDTO.Conversa editarGrupo(@PathVariable Long id, @Valid @RequestBody ChatDTO.DadosGrupo dto, @AuthenticationPrincipal UserDetails principal) {
        return grupoService.editar(principal.getUsername(), id, dto);
    }

    @PostMapping("/grupos/{id}/foto")
    @Operation(summary = "Troca a foto do grupo (administradores)")
    public ChatDTO.Conversa fotoDoGrupo(@PathVariable Long id, @RequestParam MultipartFile foto, @AuthenticationPrincipal UserDetails principal) {
        return grupoService.trocarFoto(principal.getUsername(), id, foto);
    }

    @DeleteMapping("/grupos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Exclui o grupo para todos (administradores)")
    public void excluirGrupo(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        grupoService.excluir(principal.getUsername(), id);
    }

    @PostMapping("/grupos/{id}/entrar")
    @Operation(summary = "Entra num grupo público")
    public ChatDTO.Conversa entrarNoGrupo(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        return grupoService.entrar(principal.getUsername(), id);
    }

    @GetMapping("/grupos/{id}/membros")
    @Operation(summary = "Membros do grupo, administradores primeiro")
    public List<ChatDTO.Membro> membros(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        return grupoService.membros(principal.getUsername(), id);
    }

    @PostMapping("/grupos/{id}/membros")
    @Operation(summary = "Adiciona alguém ao grupo (administradores)")
    public ChatDTO.Membro adicionarMembro(@PathVariable Long id, @Valid @RequestBody ChatDTO.NovoMembro dto, @AuthenticationPrincipal UserDetails principal) {
        return grupoService.adicionar(principal.getUsername(), id, dto.usuarioId());
    }

    @DeleteMapping("/grupos/{id}/membros/{usuarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove alguém (administradores) ou sai do grupo (o próprio membro)")
    public void removerMembro(@PathVariable Long id, @PathVariable Long usuarioId, @AuthenticationPrincipal UserDetails principal) {
        grupoService.remover(principal.getUsername(), id, usuarioId);
    }

    @PutMapping("/grupos/{id}/membros/{usuarioId}/admin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Dá ou tira o papel de administrador (administradores)")
    public void definirAdmin(@PathVariable Long id, @PathVariable Long usuarioId, @RequestParam boolean valor, @AuthenticationPrincipal UserDetails principal) {
        grupoService.definirAdmin(principal.getUsername(), id, usuarioId, valor);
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
