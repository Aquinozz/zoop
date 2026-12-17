package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
    private final pet_link.services.MeusDadosService meusDadosService;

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

    @GetMapping("/me/dados")
    @Operation(summary = "Cópia dos dados pessoais do usuário autenticado (LGPD)", description = "JSON com conta, pets, agendamentos, avaliações, mensagens enviadas, publicações e o resto.")
    public java.util.Map<String, Object> meusDados(@AuthenticationPrincipal UserDetails principal) {
        return meusDadosService.exportar(principal.getUsername());
    }

    /** A senha atual (ou o token de um login novo com o Google, nas contas criadas por ele) e a nova. */
    public record TrocarSenhaRequest(String senhaAtual, String credencialGoogle,
                                     @jakarta.validation.constraints.NotBlank(message = "informe a nova senha")
                                     @jakarta.validation.constraints.Size(min = 6, max = 72, message = "deve ter entre 6 e 72 caracteres") String novaSenha) {
    }

    @PutMapping("/me/senha")
    @Operation(summary = "Troca a senha do usuário autenticado", description = "Pede a senha atual (ou o Google, nas contas criadas por ele).")
    public ResponseEntity<Void> trocarSenha(@RequestBody @Valid TrocarSenhaRequest request, @AuthenticationPrincipal UserDetails principal) {
        service.trocarSenha(principal.getUsername(), request.senhaAtual(), request.credencialGoogle(), request.novaSenha());
        return ResponseEntity.noContent().build();
    }

    /** A senha, ou o token de um login novo com o Google nas contas criadas por ele. */
    public record ExcluirContaRequest(String senha, String credencialGoogle) {
    }

    @PostMapping("/me/excluir")
    @Operation(summary = "Exclui a conta do usuário autenticado", description = "Pede a senha (ou o Google, nas contas criadas por ele). Apaga os dados pessoais e encerra a mensalidade.")
    public ResponseEntity<Void> excluir(@RequestBody @Valid ExcluirContaRequest request, @AuthenticationPrincipal UserDetails principal) {
        service.excluirConta(principal.getUsername(), request.senha(), request.credencialGoogle());
        return ResponseEntity.noContent().build();
    }
}
