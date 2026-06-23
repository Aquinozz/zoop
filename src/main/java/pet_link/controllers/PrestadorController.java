package pet_link.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.services.PrestadorService;

import java.util.List;

@RestController
@RequestMapping("/prestadores")
@RequiredArgsConstructor
public class PrestadorController {

    private final PrestadorService prestadorService;

    @GetMapping("/{id}")
    public ResponseEntity<PrestadorResponseDTO> buscarPorId(@PathVariable Long id) {
        PrestadorResponseDTO prestador = prestadorService.buscarPorId(id);
        return ResponseEntity.ok(prestador);
    }

    @GetMapping
    public ResponseEntity<List<PrestadorResponseDTO>> listarTodosProfissionais() {
        List<PrestadorResponseDTO> profissionais = prestadorService.listarTodosProfissionais();
        return ResponseEntity.ok(profissionais);
    }
}