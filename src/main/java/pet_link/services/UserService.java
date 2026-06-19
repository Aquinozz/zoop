package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.models.UserModel;
import pet_link.repositories.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository repository;

    public UserModel criar(UserModel user){
        return repository.save(user);
    }

    public List<UserModel> listar(){
        return repository.findAll();
    }
}
