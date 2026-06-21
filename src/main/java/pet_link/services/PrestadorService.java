package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.PrestadorType;
import pet_link.models.PrestadorModel;
import pet_link.models.UserModel;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PrestadorService {

    private final PrestadorRepository repository;
    public PrestadorResponseDTO criar(PrestadorRequestDTO dto) {


        PrestadorModel prestador = new PrestadorModel();

        prestador.setNome(dto.getNomePrestador());
        prestador.setBairro(dto.getBairro());
        prestador.setType(dto.getType());
        prestador.setCidade(dto.getCidade());
        prestador.setDescricao(dto.getDescricao());
        prestador.setServicos(dto.getServicos());
        prestador.setAvaliacaoMedia(0.0);

        PrestadorModel prestadorSalvo = repository.save(prestador);

        PrestadorResponseDTO response = new PrestadorResponseDTO();

        response.setId(prestadorSalvo.getId());
        response.setType(prestadorSalvo.getType());
        response.setNomePrestador(prestadorSalvo.getNome());
        response.setDescricao(prestadorSalvo.getDescricao());
        response.setServicos(prestadorSalvo.getServicos());
        response.setCidade(prestadorSalvo.getCidade());
        response.setBairro(prestadorSalvo.getBairro());
        response.setAvaliacaoMedia(prestadorSalvo.getAvaliacaoMedia());

        return response;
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
