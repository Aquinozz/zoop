package pet_link.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pet_link.dtos.UserRequestDTO;
import pet_link.dtos.UserResponseDTO;
import pet_link.models.UserModel;
import pet_link.services.UserService;

import java.util.List;

@Tag(name = "User")
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;

    @PostMapping
    public ResponseEntity<UserResponseDTO> criar(@Valid  @RequestBody UserRequestDTO dto){

       UserResponseDTO userCriado = service.criar(dto);

       return ResponseEntity.status(HttpStatus.CREATED)
               .body(userCriado);
    }

    @GetMapping
    public List<UserModel> listar(){
        return service.listar();
    }
}
