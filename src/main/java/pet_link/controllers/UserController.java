package pet_link.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import pet_link.models.UserModel;
import pet_link.services.UserService;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;

    @PostMapping
    public UserModel criar(@RequestBody UserModel user){
        return service.criar(user);
    }

    @GetMapping
    public List<UserModel> listar(){
        return service.listar();
    }
}
