package pet_link.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.PrestadorType;
import pet_link.models.PrestadorModel;
import pet_link.services.PrestadorService;

import java.util.List;

@Tag(name = "Prestador")
@RestController
@RequestMapping("/prestadores")
@RequiredArgsConstructor
public class PrestadorController {

    private final PrestadorService service;

    @GetMapping("/buscar")
    public List<PrestadorModel> buscar(
            @RequestParam String cidade,
            @RequestParam(required = false) String bairro,
            @RequestParam(required = false) PrestadorType tipo) {

        return service.buscar(cidade, bairro, tipo);
    }

    @GetMapping("/{id}")
    public PrestadorModel buscarPorId(@PathVariable Long id){
        return service.buscarPorId(id);
    }

    @PostMapping
    public ResponseEntity<PrestadorResponseDTO> criar(@Valid @RequestBody PrestadorRequestDTO dto){

       PrestadorResponseDTO prestadorCriado = service.criar(dto);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(prestadorCriado);
    }

    @DeleteMapping("/{id}")
    public void deletar(@PathVariable Long id){
        service.deletar(id);
    }
}
