package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.SeguidorModel;

import java.util.Optional;

public interface SeguidorRepository extends JpaRepository<SeguidorModel, Long> {

    Optional<SeguidorModel> findBySeguidor_IdAndSeguido_Id(Long seguidorId, Long seguidoId);

    boolean existsBySeguidor_IdAndSeguido_Id(Long seguidorId, Long seguidoId);

    long countBySeguido_Id(Long seguidoId);
}
