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
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.AppointmentRequestDTO;
import pet_link.dtos.AppointmentResponseDTO;
import pet_link.services.AppointmentService;

import java.util.List;

@Tag(name = "Appointments", description = "Endpoints relacionados ao agendamento de consultas e serviços pet")
@RestController
@RequestMapping("/appointment")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService service;

    @PostMapping
    @Operation(summary = "Criar um novo agendamento", description = "Vincula um tutor, um pet e um prestador para uma data futura específica.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Agendamento criado com sucesso",
                    content = @Content(schema = @Schema(implementation = AppointmentResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou data inserida não é futura"),
            @ApiResponse(responseCode = "404", description = "Tutor, Pet ou Prestador não encontrado")
    })
    public ResponseEntity<AppointmentResponseDTO> criar(@Valid @RequestBody AppointmentRequestDTO dto) {
        AppointmentResponseDTO appointmentCriado = service.criar(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentCriado);
    }

    @GetMapping
    @Operation(summary = "Listar todos os agendamentos", description = "Retorna uma lista contendo todos os agendamentos cadastrados no sistema de forma mascarada.")
    @ApiResponse(responseCode = "200", description = "Lista de agendamentos recuperada com sucesso")
    public ResponseEntity<List<AppointmentResponseDTO>> listarTodos() {
        List<AppointmentResponseDTO> agendamentos = service.listarTodos();
        return ResponseEntity.ok(agendamentos);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar um agendamento existente", description = "Permite alterar campos parciais do agendamento, como data/hora, tutor ou pet com base no ID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Agendamento atualizado com sucesso"),
            @ApiResponse(responseCode = "404", description = "Agendamento não encontrado")
    })
    public ResponseEntity<AppointmentResponseDTO> atualizar(
            @Parameter(description = "ID do agendamento a ser atualizado", example = "1")
            @PathVariable Long id,
            @RequestBody AppointmentRequestDTO appointment) {
        AppointmentResponseDTO atualizado = service.atualizar(id, appointment);
        return ResponseEntity.ok(atualizado);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Deletar um agendamento", description = "Remove permanentemente um agendamento do banco de dados através do ID fornecido.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Agendamento excluído com sucesso"),
            @ApiResponse(responseCode = "404", description = "Agendamento não encontrado")
    })
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @Parameter(description = "ID do agendamento a ser removido", example = "1")
            @PathVariable Long id) {
        service.deletar(id);
    }
}