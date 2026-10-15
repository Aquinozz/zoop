package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pet_link.models.DenunciaModel;

import java.util.List;

public interface DenunciaRepository extends JpaRepository<DenunciaModel, Long> {

    List<DenunciaModel> findByResolvidaEmIsNullOrderByCriadaEmAsc();

    long countByResolvidaEmIsNull();

    List<DenunciaModel> findByPost_IdAndResolvidaEmIsNull(Long postId);

    List<DenunciaModel> findByComentario_IdAndResolvidaEmIsNull(Long comentarioId);

    boolean existsByDenunciante_IdAndPost_IdAndResolvidaEmIsNull(Long denuncianteId, Long postId);

    boolean existsByDenunciante_IdAndComentario_IdAndResolvidaEmIsNull(Long denuncianteId, Long comentarioId);

    List<DenunciaModel> findByConversa_IdAndResolvidaEmIsNull(Long conversaId);

    boolean existsByDenunciante_IdAndConversa_IdAndResolvidaEmIsNull(Long denuncianteId, Long conversaId);
}
