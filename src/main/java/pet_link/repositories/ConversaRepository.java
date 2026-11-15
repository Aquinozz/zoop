package pet_link.repositories;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.ConversaModel;

import java.util.List;
import java.util.Optional;

public interface ConversaRepository extends JpaRepository<ConversaModel, Long> {

    Optional<ConversaModel> findByChave(String chave);

    Optional<ConversaModel> findFirstByOficialTrue();

    /** Grupos públicos ativos cujo nome contém o termo (vazio traz todos), os mais movimentados primeiro. */
    @Query("""
            select c from ConversaModel c
            where c.tipo = pet_link.enums.ConversaTipo.GRUPO and c.publico = true and c.bloqueadaPor is null
              and lower(c.nome) like lower(concat('%', :termo, '%'))
            order by c.atualizadaEm desc
            """)
    List<ConversaModel> buscarGruposPublicos(@Param("termo") String termo, Pageable pageable);

    /** Em lote, sem passar pelas entidades carregadas (os membros já foram apagados assim). */
    @Modifying
    @Query("delete from ConversaModel c where c.id = :id")
    int apagar(@Param("id") Long id);
}
