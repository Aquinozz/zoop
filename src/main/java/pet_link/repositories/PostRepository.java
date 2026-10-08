package pet_link.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.PostTipo;
import pet_link.models.PostModel;

public interface PostRepository extends JpaRepository<PostModel, Long> {

    Page<PostModel> findByStatus(ConteudoStatus status, Pageable pageable);

    long countByStatus(ConteudoStatus status);

    Page<PostModel> findByStatusAndTipo(ConteudoStatus status, PostTipo tipo, Pageable pageable);

    Page<PostModel> findByAutor_IdAndStatus(Long autorId, ConteudoStatus status, Pageable pageable);

    /** Publicações do autor, inclusive as moderadas (com motivo); as que ele mesmo excluiu ficam de fora. */
    @Query("""
            select p from PostModel p
            where p.autor.id = :autorId
              and (p.status <> pet_link.enums.ConteudoStatus.REMOVIDO or p.motivoModeracao is not null)
            """)
    Page<PostModel> findDoAutor(@Param("autorId") Long autorId, Pageable pageable);
}
