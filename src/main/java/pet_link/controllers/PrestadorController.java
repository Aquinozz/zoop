package pet_link.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.services.PrestadorService;

import java.util.List;

@Tag(name = "Prestadores", description = "Endpoints relacionados ao gerenciamento de profissionais e clínicas (Prestadores)")
@RestController
@RequestMapping("/prestadores")
@RequiredArgsConstructor
public class PrestadorController {

    private final PrestadorService service;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Cadastrar um novo prestador (Apenas ADMIN)",
            description = "Registra um novo profissional ou clínica no sistema. Exige token JWT com a role ROLE_ADMIN."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Prestador cadastrado com sucesso",
                    content = @Content(schema = @Schema(implementation = PrestadorResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Dados da requisição inválidos ou e-mail duplicado"),
            @ApiResponse(responseCode = "403", description = "Acesso negado - Usuário não possui permissão de ADMIN")
    })
    public ResponseEntity<PrestadorResponseDTO> criar(@RequestBody @Valid PrestadorRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(dto));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar um prestador por ID", description = "Busca os detalhes de um profissional ou clínica específica baseado no identificador único fornecido.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Prestador encontrado com sucesso"),
            @ApiResponse(responseCode = "404", description = "Nenhum prestador encontrado com o ID fornecido")
    })
    public ResponseEntity<PrestadorResponseDTO> buscarPorId(
            @Parameter(description = "ID do prestador que deseja buscar", example = "1")
            @PathVariable Long id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @GetMapping
    @Operation(summary = "Listar todos os prestadores", description = "Retorna uma lista contendo todos os profissionais e clínicas cadastrados na plataforma, incluindo a nota média de avaliação e telefone.")
    @ApiResponse(responseCode = "200", description = "Lista de prestadores recuperada com sucesso")
    public ResponseEntity<List<PrestadorResponseDTO>> listarTodos() {
        return ResponseEntity.ok(service.listarTodosProfissionais());
    }
}