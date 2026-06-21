package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.dtos.PetRequestDTO;
import pet_link.dtos.PetResponseDTO;
import pet_link.dtos.TutorResponseDTO;
import pet_link.models.PetModel;
import pet_link.models.Users;
import pet_link.repositories.PetRepository;
import pet_link.repositories.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PetService {

    private final PetRepository repository;
    private final UserRepository userRepository;


    public PetResponseDTO criar(PetRequestDTO dto) {

        Users tutor = userRepository.findById(dto.getTutorId())
                .orElseThrow(() -> new RuntimeException("Tutor não encontrado"));

        PetModel pet = new PetModel();
        pet.setTutor(tutor);
        pet.setEspecie(dto.getEspecie());
        pet.setRaca(dto.getRaca());
        pet.setNome(dto.getNome());
        pet.setIdade(dto.getIdade());

        PetModel petSalvo = repository.save(pet);

        PetResponseDTO response = new PetResponseDTO();

        response.setId(petSalvo.getId());
        response.setRaca(petSalvo.getRaca());
        response.setEspecie(petSalvo.getEspecie());
        response.setNome(petSalvo.getNome());
        response.setIdade(petSalvo.getIdade());

        if (petSalvo.getTutor() != null) {
            response.setTutor(new TutorResponseDTO(petSalvo.getTutor()));
        }

        return response;
    }

    public List<PetModel> listarTodos(){
        return repository.findAll();
    }

    public PetModel buscarPorId(Long id){
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pet não encontrado"));
    }

    public void deletar(Long id){
        PetModel pet = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pet not found"));

        repository.delete(pet);
    }
}