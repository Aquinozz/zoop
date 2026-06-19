package pet_link.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import pet_link.models.PetModel;
import pet_link.services.PetService;

import java.util.List;

@RestController
@RequestMapping("/pets")
@RequiredArgsConstructor
public class PetController {

    private final PetService service;

    @PostMapping
    public PetModel criar(@RequestBody PetModel pet){
        return service.criar(pet);
    }

    @GetMapping
    public List<PetModel> listar(){
        return service.listarTodos();
    }

    @GetMapping("/{id}")
    public PetModel buscar(@PathVariable Long id){
        return service.buscarPorId(id);
    }

    @DeleteMapping("/{id}")
    public void deletar(@PathVariable Long id){
        service.deletar(id);
    }
}
