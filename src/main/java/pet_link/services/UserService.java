package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.stereotype.Service;
import pet_link.dtos.UserRequestDTO;
import pet_link.dtos.UserResponseDTO;
import pet_link.models.UserModel;
import pet_link.repositories.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository repository;

    public UserResponseDTO criar(UserRequestDTO dto){

        UserModel user = new UserModel();

        user.setEmail(dto.getEmail());
        user.setName(dto.getName());
        user.setRole(dto.getRole());
        user.setPassword(dto.getPassword());

        UserModel userSalvo = repository.save(user);

        UserResponseDTO response = new UserResponseDTO();

        response.setId(userSalvo.getId());
        response.setName(userSalvo.getName());
        response.setEmail(userSalvo.getEmail());
        response.setPassword(userSalvo.getPassword());
        response.setRole(userSalvo.getRole());

        return response;


    }

    public List<UserModel> listar(){
        return repository.findAll();
    }
}
