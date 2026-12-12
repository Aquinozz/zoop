package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.SeguidorModel;

import java.util.List;
import java.util.Optional;

public interface SeguidorRepository extends JpaRepository<SeguidorModel, Long> {

    Optional<SeguidorModel> findBySeguidor_IdAndSeguido_Id(Long seguidorId, Long seguidoId);

    boolean existsBySeguidor_IdAndSeguido_Id(Long seguidorId, Long seguidoId);

    long countBySeguido_Id(Long seguidoId);

    @Modifying
    @Query("delete from SeguidorModel s where s.seguidor.id = :usuarioId or s.seguido.id = :usuarioId")
    int apagarDoUsuario(@Param("usuarioId") Long usuarioId);

    List<SeguidorModel> findBySeguidor_Id(Long seguidorId);

    List<SeguidorModel> findBySeguido_Id(Long seguidoId);
}
