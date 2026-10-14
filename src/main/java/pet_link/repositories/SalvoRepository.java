package pet_link.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.PostModel;
import pet_link.models.SalvoModel;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SalvoRepository extends JpaRepository<SalvoModel, Long> {

    Optional<SalvoModel> findByPost_IdAndUsuario_Id(Long postId, Long usuarioId);

    /** Publicações salvas pelo usuário que continuam publicadas, das mais recentes para as mais antigas. */
    @Query("""
            select s.post from SalvoModel s
            where s.usuario.id = :usuarioId and s.post.status = pet_link.enums.ConteudoStatus.PUBLICADO
            order by s.post.criadoEm desc
            """)
    Page<PostModel> findPostsSalvos(@Param("usuarioId") Long usuarioId, Pageable pageable);

    @Query("select s.post.id from SalvoModel s where s.usuario.id = :usuarioId and s.post.id in :postIds")
    List<Long> findIdsSalvos(@Param("usuarioId") Long usuarioId, @Param("postIds") Collection<Long> postIds);
}
