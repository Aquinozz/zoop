package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.ReacaoModel;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReacaoRepository extends JpaRepository<ReacaoModel, Long> {

    List<ReacaoModel> findByPost_IdIn(Collection<Long> postIds);

    Optional<ReacaoModel> findByPost_IdAndUsuario_Id(Long postId, Long usuarioId);
}
