package pet_link.repositories;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.MembroModel;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MembroRepository extends JpaRepository<MembroModel, Long> {

    /** Participações do usuário com a conversa junto, da conversa mais recente para a mais antiga. */
    @Query("select m from MembroModel m join fetch m.conversa c where m.usuario.id = :usuarioId order by c.atualizadaEm desc")
    List<MembroModel> findDoUsuario(@Param("usuarioId") Long usuarioId);

    Optional<MembroModel> findByConversa_IdAndUsuario_Id(Long conversaId, Long usuarioId);

    @EntityGraph(attributePaths = {"usuario", "usuario.prestador", "usuario.roles"})
    List<MembroModel> findByConversa_IdOrderByEntrouEmAsc(Long conversaId);

    /** Os outros participantes das conversas indicadas, com o que o Autor precisa numa consulta só. */
    @EntityGraph(attributePaths = {"usuario", "usuario.prestador", "usuario.roles"})
    List<MembroModel> findByConversa_IdInAndUsuario_IdNot(Collection<Long> conversaIds, Long usuarioId);

    /** Linhas [conversaId, quantidade de membros]. */
    @Query("select m.conversa.id, count(m) from MembroModel m where m.conversa.id in :conversaIds group by m.conversa.id")
    List<Object[]> contarPorConversa(@Param("conversaIds") Collection<Long> conversaIds);

    long countByConversa_Id(Long conversaId);

    boolean existsByConversa_IdAndAdminTrue(Long conversaId);

    List<MembroModel> findByUsuario_Id(Long usuarioId);

    @Modifying
    @Query("delete from MembroModel m where m.conversa.id = :conversaId")
    int apagarDaConversa(@Param("conversaId") Long conversaId);
}
