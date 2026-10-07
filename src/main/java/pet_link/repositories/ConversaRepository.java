package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.ConversaModel;

import java.util.List;
import java.util.Optional;

public interface ConversaRepository extends JpaRepository<ConversaModel, Long> {

    @Query("select c from ConversaModel c where c.tutor.id = :usuarioId or c.prestador.id = :usuarioId order by c.atualizadaEm desc")
    List<ConversaModel> findDoUsuario(@Param("usuarioId") Long usuarioId);

    Optional<ConversaModel> findByTutor_IdAndPrestador_Id(Long tutorId, Long prestadorId);
}
