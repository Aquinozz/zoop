package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pet_link.dtos.AdminDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.services.AdminService;

@RestController
@Tag(name = "Admin", description = "Painel do administrador")
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService service;

    @GetMapping("/resumo")
    @Operation(summary = "Números gerais da plataforma")
    public AdminDTO.Resumo resumo() {
        return service.resumo();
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
