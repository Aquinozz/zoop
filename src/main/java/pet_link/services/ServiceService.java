package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.dtos.ServiceRequestDTO;
import pet_link.models.PrestadorModel;
import pet_link.models.ServiceModel;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.ServiceRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ServiceService {

    private final ServiceRepository repository;
    private final PrestadorRepository prestadorRepository;

    public ServiceModel criar(ServiceRequestDTO dto) {

        PrestadorModel prestador = prestadorRepository.findById(dto.getPrestadorId())
                .orElseThrow(() -> new RuntimeException("Prestador não encontrado"));

        ServiceModel servico = new ServiceModel();

        servico.setName(dto.getName());
        servico.setPrice(dto.getPrice());
        return repository.save(servico);
    }

    public List<ServiceModel> listar() {
        return repository.findAll();
    }

    public ServiceModel buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Serviço não encontrado"));
    }

    public void deletar(Long id) {
        repository.deleteById(id);
    }
}