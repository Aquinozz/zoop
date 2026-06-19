package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.models.PetModel;
import pet_link.repositories.PetRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PetService {

    private final PetRepository repository;

    public PetModel criar(PetModel pet){
        return repository.save(pet);
    }

    public List<PetModel> listarTodos(){
        return repository.findAll();
    }

    public PetModel buscarPorId(Long id){
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pet não encontrado"));
    }

    public void deletar(Long id){
        repository.deleteById(id);
    }
}