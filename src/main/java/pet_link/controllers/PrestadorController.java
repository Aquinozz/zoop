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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.AtualizarPrestadorDto;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import pet_link.dtos.LocalDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.dtos.ReviewResponseDTO;
import pet_link.enums.PrestadorType;
import pet_link.services.AppointmentService;
import pet_link.services.ReviewService;
import pet_link.services.PrestadorService;

import java.util.List;

@Tag(name = "Prestadores", description = "Endpoints relacionados ao gerenciamento de profissionais e clínicas")
@RestController
@RequestMapping("/prestadores")
@RequiredArgsConstructor
public class PrestadorController {

    private final PrestadorService service;
    private final AppointmentService appointmentService;
    private final ReviewService reviewService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Cadastrar um novo prestador (Apenas ADMIN)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Prestador cadastrado com sucesso",
                    content = @Content(schema = @Schema(implementation = PrestadorResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou e-mail duplicado"),
            @ApiResponse(responseCode = "403", description = "Acesso negado")
    })
    public ResponseEntity<PrestadorResponseDTO> criar(@RequestBody @Valid PrestadorRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(dto));
    }

    @GetMapping
    @Operation(summary = "Listar todos os prestadores")
    @ApiResponse(responseCode = "200", description = "Lista de prestadores recuperada com sucesso")
    public ResponseEntity<List<PrestadorResponseDTO>> listarTodos() {
        return ResponseEntity.ok(service.listarTodosProfissionais());
    }

    @GetMapping("/top-avaliados")
    @Operation(summary = "Listar prestadores mais bem avaliados",
            description = "Retorna os prestadores com maior avaliação média, limitado ao parâmetro limit")
    @ApiResponse(responseCode = "200", description = "Lista de prestadores mais bem avaliados")
    public ResponseEntity<List<PrestadorResponseDTO>> listarTopAvaliados(
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(service.listarTopAvaliados(limit));
    }

    @GetMapping("/proximos")
    @Operation(summary = "Listar prestadores próximos",
            description = "Retorna prestadores ordenados por distância dentro de um raio em km")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lista de prestadores próximos"),
            @ApiResponse(responseCode = "400", description = "Parâmetros inválidos")
    })
    public ResponseEntity<List<PrestadorResponseDTO>> listarProximos(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "50") double raio) {
        return ResponseEntity.ok(service.listarProximos(lat, lng, raio));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar um prestador por ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Prestador encontrado"),
            @ApiResponse(responseCode = "404", description = "Prestador não encontrado")
    })
    public ResponseEntity<PrestadorResponseDTO> buscarPorId(
            @Parameter(description = "ID do prestador", example = "1")
            @PathVariable Long id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @GetMapping("/busca")
    @Operation(summary = "Busca paginada de prestadores",
            description = "Filtra por texto, tipos, local, bairros e nota mínima. ordem: relevancia (padrão), avaliacao ou nome.")
    public ResponseEntity<PaginaDTO<PrestadorResponseDTO>> buscar(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<PrestadorType> tipos,
            @RequestParam(required = false) String local,
            @RequestParam(required = false) List<String> bairros,
            @RequestParam(required = false) Double notaMin,
            @RequestParam(required = false) BigDecimal precoMax,
            @RequestParam(defaultValue = "relevancia") String ordem,
            @Parameter(description = "Só quem atende neste dia (semana configurada e data não bloqueada)", example = "2026-12-12")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(service.buscar(q, tipos, local, bairros, notaMin, precoMax, ordem, dia, page, size));
    }

    @GetMapping("/locais")
    @Operation(summary = "Bairros e cidades com prestadores", description = "Usado nos filtros e nas sugestões de local.")
    public ResponseEntity<List<LocalDTO>> listarLocais() {
        return ResponseEntity.ok(service.listarLocais());
    }

    @GetMapping("/{id}/avaliacoes")
    @Operation(summary = "Avaliações públicas de um prestador", description = "Paginadas, mais recentes primeiro.")
    public ResponseEntity<PaginaDTO<ReviewResponseDTO>> avaliacoes(
            @Parameter(description = "ID do prestador", example = "1")
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(reviewService.listarDoPrestador(id, page, size));
    }

    @GetMapping("/{id}/horarios-ocupados")
    @Operation(summary = "Horários já ocupados do prestador em um dia",
            description = "Retorna os horários (HH:mm) com agendamento ativo, sem dados de quem agendou. Com o serviço, "
                    + "num prestador que atende serviços diferentes no mesmo horário, só contam os do mesmo serviço.")
    public ResponseEntity<List<String>> horariosOcupados(
            @Parameter(description = "ID do prestador", example = "1")
            @PathVariable Long id,
            @Parameter(description = "Dia no formato ISO", example = "2026-10-12")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @Parameter(description = "Serviço escolhido (opcional)", example = "Banho e Tosa")
            @RequestParam(required = false) String servico) {
        return ResponseEntity.ok(appointmentService.horariosOcupados(id, data, servico));
    }

    @GetMapping("/{id}/horarios-confirmados")
    @Operation(summary = "Horários já confirmados do prestador em um dia",
            description = "Retorna os horários (HH:mm) com agendamento confirmado, sem dados de quem agendou. "
                    + "A tela de agendamento não oferece esses horários; os outros ocupados aparecem indisponíveis.")
    public ResponseEntity<List<String>> horariosConfirmados(
            @Parameter(description = "ID do prestador", example = "1")
            @PathVariable Long id,
            @Parameter(description = "Dia no formato ISO", example = "2026-10-12")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @Parameter(description = "Serviço escolhido (opcional)", example = "Banho e Tosa")
            @RequestParam(required = false) String servico) {
        return ResponseEntity.ok(appointmentService.horariosConfirmados(id, data, servico));
    }

    @PatchMapping("/meu-perfil")
    @Operation(summary = "Atualizar perfil do prestador logado",
            description = "Permite que o prestador atualize seus serviços, descrição, telefone, cidade e bairro.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Perfil atualizado com sucesso"),
            @ApiResponse(responseCode = "403", description = "Acesso negado")
    })
    public ResponseEntity<PrestadorResponseDTO> atualizarMeuPerfil(
            @RequestBody AtualizarPrestadorDto dto,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(service.atualizarPerfil(dto, userDetails.getUsername()));
    }

    @PostMapping("/upload-foto")
    @Operation(summary = "Upload da foto de perfil do prestador logado")
    public ResponseEntity<PrestadorResponseDTO> uploadFoto(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(service.uploadFoto(userDetails.getUsername(), file));
    }

    @PostMapping("/upload-banner")
    @Operation(summary = "Upload do banner do prestador logado")
    public ResponseEntity<PrestadorResponseDTO> uploadBanner(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(service.uploadBanner(userDetails.getUsername(), file));
    }

    @DeleteMapping("/banner")
    @Operation(summary = "Remove o banner do prestador logado")
    public ResponseEntity<PrestadorResponseDTO> removerBanner(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(service.removerBanner(userDetails.getUsername()));
    }
}