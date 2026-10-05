package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.MeResponseDto;
import pet_link.dtos.TokenResponseDto;
import pet_link.services.AuthenticationService;
import pet_link.services.UsuarioService;

@RestController
@Tag(name = "Usuários", description = "Operações da conta do usuário autenticado")
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService service;
    private final AuthenticationService authenticationService;

    @PostMapping("/me/renovar-token")
    @Operation(summary = "Renova o token do usuário autenticado", description = "Exige um token ainda válido.")
    public ResponseEntity<TokenResponseDto> renovarToken(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(authenticationService.renovar(principal.getUsername()));
    }

    @PostMapping("/me/foto")
    @Operation(summary = "Upload da foto de perfil do usuário autenticado", description = "Usado por tutores; profissionais usam /prestadores/upload-foto.")
    public ResponseEntity<MeResponseDto> uploadFoto(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(service.uploadFoto(principal.getUsername(), file));
    }
}
