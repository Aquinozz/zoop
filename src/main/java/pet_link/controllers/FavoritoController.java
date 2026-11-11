package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.services.FavoritoService;

import java.util.List;

@Tag(name = "Favoritos", description = "Profissionais favoritos do tutor")
@RestController
@RequestMapping("/favoritos")
@RequiredArgsConstructor
public class FavoritoController {

    private final FavoritoService service;

    @GetMapping
    @Operation(summary = "Listar favoritos", description = "Profissionais favoritados pelo tutor, os mais recentes primeiro.")
    public List<PrestadorResponseDTO> listar(@AuthenticationPrincipal UserDetails principal) {
        return service.listar(principal.getUsername());
    }

    @PutMapping("/{prestadorId}")
    @Operation(summary = "Favoritar um profissional", description = "Recebe o ID do usuário do profissional. Idempotente.")
    public ResponseEntity<Void> favoritar(@PathVariable Long prestadorId, @AuthenticationPrincipal UserDetails principal) {
        service.favoritar(prestadorId, principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{prestadorId}")
    @Operation(summary = "Tirar dos favoritos")
    public ResponseEntity<Void> desfavoritar(@PathVariable Long prestadorId, @AuthenticationPrincipal UserDetails principal) {
        service.desfavoritar(prestadorId, principal.getUsername());
        return ResponseEntity.noContent().build();
    }
}
