package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.PrestadorType;
import pet_link.models.PrestadorModel;
import pet_link.repositories.PrestadorRepository;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PrestadorService {

    private final PrestadorRepository repository;

    public PrestadorResponseDTO criar(PrestadorRequestDTO dto) {
        PrestadorModel prestador = new PrestadorModel();

        prestador.setUser(dto.getUser());
        prestador.setBairro(dto.getBairro());
        prestador.setType(dto.getType());
        prestador.setCidade(dto.getCidade());
        prestador.setDescricao(dto.getDescricao());

        PrestadorModel prestadorSalvo = repository.save(prestador);

        return new PrestadorResponseDTO(

                prestadorSalvo.getId(),
                prestadorSalvo.getUser(),
                prestadorSalvo.getType(),
                prestadorSalvo.getCidade(),
                prestadorSalvo.getBairro(),
                prestadorSalvo.getAvaliacaoMedia()
            );

    }

    public PrestadorModel buscarPorId(Long id){
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Prestador não encontrado"));
    }

    public void deletar(Long id){
        repository.deleteById(id);
    }

    public List<PrestadorModel> buscar(
            String cidade,
            String bairro,
            PrestadorType tipo){

        if (bairro != null && tipo != null) {
            return repository.findByCidadeIgnoreCaseAndBairroIgnoreCaseAndType(
                    cidade, bairro, tipo);
        }

        if (bairro != null) {
            return repository.findByCidadeIgnoreCaseAndBairroIgnoreCase(
                    cidade, bairro);
        }

        if (tipo != null) {
            return repository.findByCidadeIgnoreCaseAndType(
                    cidade, tipo);
        }

        return repository.findByCidadeIgnoreCase(cidade);
    }
}
