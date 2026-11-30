package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pet_link.dtos.AdminDTO;
import pet_link.dtos.ChatDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.services.AdminService;
import pet_link.services.GrupoService;

import java.util.List;

@RestController
@Tag(name = "Admin", description = "Painel do administrador")
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService service;
    private final GrupoService grupoService;

    @GetMapping("/avisos")
    @Operation(summary = "Avisos já publicados no grupo Avisos Zoop, do mais novo ao mais antigo")
    public List<ChatDTO.Mensagem> avisos(@AuthenticationPrincipal UserDetails principal) {
        return grupoService.avisos(principal.getUsername());
    }

    @PostMapping("/avisos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Publica um aviso para todos os membros no grupo Avisos Zoop")
    public ChatDTO.Mensagem publicarAviso(@Valid @RequestBody ChatDTO.NovoAviso dto, @AuthenticationPrincipal UserDetails principal) {
        return grupoService.publicarAviso(principal.getUsername(), dto.texto());
    }

    @GetMapping("/resumo")
    @Operation(summary = "Números gerais da plataforma")
    public AdminDTO.Resumo resumo() {
        return service.resumo();
    }

    @GetMapping("/profissionais")
    @Operation(summary = "Profissionais com a situação da mensalidade, inclusive os bloqueados")
    public PaginaDTO<PrestadorResponseDTO> profissionais(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean pendentes,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.profissionais(q, pendentes, page, size);
    }

    @PutMapping("/profissionais/{id}")
    @Operation(summary = "Corrige nome, tipo, contato, local e serviços de um profissional")
    public PrestadorResponseDTO editarProfissional(@PathVariable Long id, @Valid @RequestBody AdminDTO.EditarProfissional dto) {
        return service.editarProfissional(id, dto);
    }

    @PutMapping("/profissionais/{id}/verificado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Concede ou retira o selo de profissional verificado")
    public void definirVerificado(@PathVariable Long id, @RequestParam boolean valor) {
        service.definirVerificado(id, valor);
    }

    @PutMapping("/profissionais/{id}/verificacao/recusa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Recusa o selo de verificado e avisa o profissional do motivo")
    public void recusarVerificacao(@PathVariable Long id, @Valid @RequestBody AdminDTO.RecusaVerificacao dto) {
        service.recusarVerificacao(id, dto.motivo());
    }

    @PutMapping("/usuarios/{id}/ativo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desativa ou reativa uma conta")
    public void definirAtivo(@PathVariable Long id, @RequestParam boolean valor, @AuthenticationPrincipal UserDetails principal) {
        service.definirAtivo(principal.getUsername(), id, valor);
    }

    @PutMapping("/profissionais/{id}/isento")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Isenta o profissional da mensalidade ou passa a cobrá-lo")
    public void definirIsento(@PathVariable Long id, @RequestParam boolean valor) {
        service.definirIsento(id, valor);
    }

    @PutMapping("/usuarios/{id}/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Define uma senha nova para o usuário (recuperação de senha)")
    public void redefinirSenha(@PathVariable Long id, @Valid @RequestBody AdminDTO.NovaSenha dto, @AuthenticationPrincipal UserDetails principal) {
        service.redefinirSenha(principal.getUsername(), id, dto.senha());
    }

    @GetMapping("/usuarios")
    @Operation(summary = "Usuários, com busca por nome ou e-mail")
    public PaginaDTO<AdminDTO.Usuario> usuarios(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.usuarios(q, page, size);
    }
}
