package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.FavoritoModel;

import java.util.List;
import java.util.Optional;

public interface FavoritoRepository extends JpaRepository<FavoritoModel, Long> {

    List<FavoritoModel> findByTutor_IdOrderByCriadoEmDesc(Long tutorId);

    Optional<FavoritoModel> findByTutor_IdAndPrestador_Id(Long tutorId, Long prestadorId);

    @Modifying
    @Query("delete from FavoritoModel f where f.tutor.id = :usuarioId or f.prestador.id = :usuarioId")
    int apagarDoUsuario(@Param("usuarioId") Long usuarioId);
}
