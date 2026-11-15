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
    @Operation(summary = "Feed da comunidade", description = "meus: as do próprio usuário, inclusive as moderadas; salvos; seguindo; q: busca no texto; autorId; tipo.")
    public PaginaDTO<ComunidadeDTO.Post> listar(
            @RequestParam(required = false) PostTipo tipo,
            @RequestParam(defaultValue = "false") boolean meus,
            @RequestParam(required = false) Long autorId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean salvos,
            @RequestParam(defaultValue = "false") boolean seguindo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetails principal) {
        return service.listar(principal.getUsername(), new ComunidadeDTO.Filtro(tipo, meus, autorId, q, salvos, seguindo), page, size);
    }

    @PutMapping("/posts/{id}")
    @Operation(summary = "Edita o texto e o tipo da própria publicação")
    public ComunidadeDTO.Post editar(@PathVariable Long id, @Valid @RequestBody ComunidadeDTO.EditarPost dto, @AuthenticationPrincipal UserDetails principal) {
        return service.editar(principal.getUsername(), id, dto);
    }

    @PutMapping("/posts/{id}/salvo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Guarda a publicação nos salvos")
    public void salvar(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        service.salvar(principal.getUsername(), id, true);
    }

    @DeleteMapping("/posts/{id}/salvo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void tirarDosSalvos(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        service.salvar(principal.getUsername(), id, false);
    }

    @PutMapping("/perfis/{id}/seguir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Passa a seguir um membro")
    public void seguir(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        service.seguir(principal.getUsername(), id, true);
    }

    @DeleteMapping("/perfis/{id}/seguir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deixarDeSeguir(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        service.seguir(principal.getUsername(), id, false);
    }

    @GetMapping("/perfis")
    @Operation(summary = "Busca pessoas pelo nome (a partir de 2 letras)")
    public List<ComunidadeDTO.Autor> buscarPerfis(@RequestParam(required = false) String q) {
        return service.buscarPerfis(q);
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

    @GetMapping("/pets/{id}/fotos")
    @Operation(summary = "Fotos das publicações em que o pet foi marcado")
    public List<String> fotosDoPet(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        return service.fotosDoPet(principal.getUsername(), id);
    }

    @GetMapping("/moderacao/denuncias/{id}/mensagens")
    @Operation(summary = "Mensagens de uma conversa denunciada (admin)", description = "Só enquanto a denúncia está pendente.")
    public List<ComunidadeDTO.MensagemDenunciada> mensagensDenunciadas(@PathVariable Long id) {
        return service.mensagensDenunciadas(id);
    }

    @GetMapping("/moderacao/denuncias/{id}/midia/{arquivo}")
    @Operation(summary = "Foto de uma mensagem da conversa denunciada (admin)")
    public ResponseEntity<byte[]> midiaDenunciada(@PathVariable Long id, @PathVariable String arquivo) {
        ArquivoModel foto = service.midiaDenunciada(id, arquivo);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.getContentType()))
                .cacheControl(CacheControl.noStore())
                .body(foto.getConteudo());
    }

    @GetMapping("/midia/{arquivo}")
    @Operation(summary = "Foto de uma publicação; exige login, ao contrário de /uploads")
    public ResponseEntity<byte[]> midia(@PathVariable String arquivo) {
        ArquivoModel foto = service.midia(arquivo);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                .body(foto.getConteudo());
    }
}
