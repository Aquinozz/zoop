package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.ComunidadeDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.enums.PostTipo;
import pet_link.services.ComunidadeService;

import java.time.Duration;
import java.util.List;

@RestController
@Tag(name = "Comunidade", description = "Rede social interna, só para usuários logados")
@RequestMapping("/comunidade")
@RequiredArgsConstructor
public class ComunidadeController {

    private final ComunidadeService service;

    @GetMapping("/posts")
    @Operation(summary = "Feed da comunidade", description = "Com meus=true, lista as publicações do próprio usuário, inclusive as moderadas.")
    public PaginaDTO<ComunidadeDTO.Post> listar(
            @RequestParam(required = false) PostTipo tipo,
            @RequestParam(defaultValue = "false") boolean meus,
            @RequestParam(required = false) Long autorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetails principal) {
        return service.listar(principal.getUsername(), tipo, meus, autorId, page, size);
    }

    @GetMapping("/perfis/me")
    @Operation(summary = "Perfil do próprio usuário na comunidade")
    public ComunidadeDTO.Perfil meuPerfil(@AuthenticationPrincipal UserDetails principal) {
        return service.perfil(principal.getUsername(), null);
    }

    @GetMapping("/perfis/{id}")
    @Operation(summary = "Perfil de um membro: apresentação, cidade e pets que ele escolheu mostrar")
    public ComunidadeDTO.Perfil perfil(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        return service.perfil(principal.getUsername(), id);
    }

    @PutMapping("/perfil")
    @Operation(summary = "Atualiza apresentação, cidade e visibilidade dos pets do próprio perfil")
    public ComunidadeDTO.Perfil editarPerfil(@Valid @RequestBody ComunidadeDTO.EditarPerfil dto, @AuthenticationPrincipal UserDetails principal) {
        return service.editarPerfil(principal.getUsername(), dto);
    }

    @PostMapping("/posts")
    @Operation(summary = "Publica texto com até 4 fotos e, opcionalmente, um pet do autor")
    public ResponseEntity<ComunidadeDTO.Post> criar(
            @RequestParam String texto,
            @RequestParam(required = false) PostTipo tipo,
            @RequestParam(required = false) Long petId,
            @RequestParam(required = false) List<MultipartFile> fotos,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(principal.getUsername(), texto, tipo, petId, fotos));
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirPost(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        service.excluirPost(principal.getUsername(), id);
    }

    @GetMapping("/posts/{id}/comentarios")
    public List<ComunidadeDTO.Comentario> comentarios(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        return service.comentarios(principal.getUsername(), id);
    }

    @PostMapping("/posts/{id}/comentarios")
    public ResponseEntity<ComunidadeDTO.Comentario> comentar(
            @PathVariable Long id,
            @Valid @RequestBody ComunidadeDTO.NovoComentario dto,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.comentar(principal.getUsername(), id, dto.texto()));
    }

    @DeleteMapping("/comentarios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirComentario(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        service.excluirComentario(principal.getUsername(), id);
    }

    @PutMapping("/posts/{id}/reacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reagir(@PathVariable Long id, @Valid @RequestBody ComunidadeDTO.Reacao dto, @AuthenticationPrincipal UserDetails principal) {
        service.reagir(principal.getUsername(), id, dto.tipo());
    }

    @DeleteMapping("/posts/{id}/reacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerReacao(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        service.removerReacao(principal.getUsername(), id);
    }

    @PostMapping("/denuncias")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Denuncia uma publicação ou um comentário para a moderação")
    public void denunciar(@Valid @RequestBody ComunidadeDTO.NovaDenuncia dto, @AuthenticationPrincipal UserDetails principal) {
        service.denunciar(principal.getUsername(), dto);
    }

    @GetMapping("/moderacao/denuncias")
    @Operation(summary = "Fila de denúncias pendentes (admin)")
    public List<ComunidadeDTO.Denuncia> filaDeModeracao() {
        return service.filaDeModeracao();
    }

    @PostMapping("/moderacao/denuncias/{id}/decisao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mantém, oculta ou remove o conteúdo denunciado (admin)")
    public void decidir(@PathVariable Long id, @Valid @RequestBody ComunidadeDTO.Decisao dto, @AuthenticationPrincipal UserDetails principal) {
        service.decidir(principal.getUsername(), id, dto.decisao(), dto.motivo());
    }

    @GetMapping("/midia/{arquivo}")
    @Operation(summary = "Foto de uma publicação; exige login, ao contrário de /uploads")
    public ResponseEntity<Resource> midia(@PathVariable String arquivo) {
        Resource resource = service.midia(arquivo);
        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(resource).orElse(MediaType.APPLICATION_OCTET_STREAM))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                .body(resource);
    }
}
