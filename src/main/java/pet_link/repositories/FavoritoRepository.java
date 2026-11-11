package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.FavoritoModel;

import java.util.List;
import java.util.Optional;

public interface FavoritoRepository extends JpaRepository<FavoritoModel, Long> {

    List<FavoritoModel> findByTutor_IdOrderByCriadoEmDesc(Long tutorId);

    Optional<FavoritoModel> findByTutor_IdAndPrestador_Id(Long tutorId, Long prestadorId);
}
