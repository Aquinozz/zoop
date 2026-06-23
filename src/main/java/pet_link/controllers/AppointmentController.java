package pet_link.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.AppointmentRequestDTO;
import pet_link.dtos.AppointmentResponseDTO;
import pet_link.models.AppointmentModel;
import pet_link.services.AppointmentService;

import java.util.List;

@Tag(name = "Appointments", description = "Endpoints relacionados a encontros marcados com clientes")
@RestController
@RequestMapping("/appointment")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService service;

    @PostMapping
    public ResponseEntity<AppointmentResponseDTO> criar (@Valid @RequestBody AppointmentRequestDTO dto){

        AppointmentResponseDTO appointmentCriado = service.criar(dto);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(appointmentCriado);
    }

    @GetMapping
    public ResponseEntity<List<AppointmentResponseDTO>> listarTodos() {
        List<AppointmentResponseDTO> agendamentos = service.listarTodos();
        return ResponseEntity.ok(agendamentos);
    }

    @PutMapping("/{id}")
    public AppointmentResponseDTO atualizar(@PathVariable Long id, @RequestBody AppointmentRequestDTO appointment){
        return service.atualizar(id, appointment);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id){
        service.deletar(id);
    }

}
