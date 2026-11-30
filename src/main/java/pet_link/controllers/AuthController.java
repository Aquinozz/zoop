package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.LoginRequestDto;
import pet_link.dtos.MeResponseDto;
import pet_link.dtos.RegisterRequestDto;
import pet_link.dtos.TokenResponseDto;
import pet_link.models.Users;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.services.PrestadorService;
import pet_link.services.GoogleService;
import pet_link.repositories.UserRepository;
import pet_link.services.AuthenticationService;

import java.util.Map;

@Slf4j
@RestController
@Tag(name = "Authentication", description = "Operações relacionadas a controle de acesso, login e registros de novos usuários")
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationService authenticationService;
    private final UserRepository userRepository;
    private final PrestadorService prestadorService;
    private final GoogleService googleService;

    @Value("${app.contato-email}")
    private String contatoEmail;

    @GetMapping("/contato")
    @Operation(summary = "E-mail da equipe, mostrado em \"Esqueceu a senha?\"")
    public Map<String, String> contato() {
        return Map.of("email", contatoEmail);
    }

    @GetMapping("/google")
    @Operation(summary = "ID do cliente do login com Google; vazio quando o login com Google está desligado")
    public Map<String, String> google() {
        return Map.of("clientId", googleService.clientId());
    }

    public record LoginGoogleRequest(@NotBlank String credencial, boolean aceitouTermos) {
    }

    @PostMapping("/google")
    @Operation(summary = "Entra com o Google; cria uma conta de tutor se ainda não existe e os termos foram aceitos")
    public TokenResponseDto loginGoogle(@RequestBody @Valid LoginGoogleRequest request) {
        return authenticationService.loginGoogle(request.credencial(), request.aceitouTermos());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar um novo usuário")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Usuário registrado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados cadastrais inválidos ou e-mail já em uso")
    })
    public void register(@RequestBody @Valid RegisterRequestDto registerRequestDto) throws Exception {
        log.info("Recebendo requisição de registro para o e-mail: {}", registerRequestDto.getEmail());
        authenticationService.register(registerRequestDto);
    }

    @PostMapping("/register-profissional")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastro feito pelo próprio profissional",
            description = "Com a cobrança ligada, a conta nasce aguardando a assinatura da mensalidade.")
    public void registerProfissional(@RequestBody @Valid PrestadorRequestDTO dto) {
        log.info("Recebendo cadastro de profissional para o e-mail: {}", dto.getEmail());
        prestadorService.registrar(dto);
    }

    @PostMapping("/login")
    @Operation(summary = "Realizar login / Autenticação")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Autenticação bem-sucedida.",
                    content = @Content(schema = @Schema(implementation = TokenResponseDto.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas"),
            @ApiResponse(responseCode = "400", description = "Formato de requisição inválido")
    })
    public TokenResponseDto login(@RequestBody @Valid LoginRequestDto loginRequestDto) throws Exception {
        log.info("Iniciando tentativa de login para o usuário: {}", loginRequestDto.getEmail());
        return authenticationService.login(loginRequestDto);
    }

    @GetMapping("/me")
    @Operation(summary = "Retorna dados do usuário autenticado")
    @ApiResponse(responseCode = "200", description = "Dados do usuário logado")
    public ResponseEntity<MeResponseDto> me(@AuthenticationPrincipal UserDetails userDetails) {
        Users user = userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        return ResponseEntity.ok(new MeResponseDto(user));
    }
}