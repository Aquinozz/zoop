package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.enums.ConteudoStatus;
import pet_link.models.ComentarioModel;

import java.util.Collection;
import java.util.List;

public interface ComentarioRepository extends JpaRepository<ComentarioModel, Long> {

    List<ComentarioModel> findByPost_IdAndStatusOrderByCriadoEmAsc(Long postId, ConteudoStatus status);

    /** Linhas [postId, quantidade de comentários publicados]. */
    @Query("""
            select c.post.id, count(c) from ComentarioModel c
            where c.post.id in :postIds and c.status = pet_link.enums.ConteudoStatus.PUBLICADO
            group by c.post.id
            """)
    List<Object[]> contarPorPost(@Param("postIds") Collection<Long> postIds);

    /** Exclusão da conta: os comentários saem do site e o texto deixa de existir. */
    @Modifying
    @Query("update ComentarioModel c set c.texto = '', c.status = pet_link.enums.ConteudoStatus.REMOVIDO where c.autor.id = :autorId")
    int apagarDoAutor(@Param("autorId") Long autorId);

    /** Comentários do usuário, para a cópia dos dados (LGPD). */
    List<ComentarioModel> findByAutor_IdOrderByCriadoEmAsc(Long autorId);
}
