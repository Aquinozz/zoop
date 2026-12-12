package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.MensagemModel;

import java.util.List;
import java.util.Optional;

public interface MensagemRepository extends JpaRepository<MensagemModel, Long> {

    List<MensagemModel> findByConversa_IdAndIdGreaterThanOrderByIdAsc(Long conversaId, Long id);

    List<MensagemModel> findTop100ByConversa_IdOrderByIdDesc(Long conversaId);

    Optional<MensagemModel> findByFoto(String foto);

    /** Linhas [conversaId, quantidade] das mensagens que o usuário ainda não leu, em todas as conversas dele. */
    @Query("""
            select m.conversa.id, count(m) from MensagemModel m, MembroModel eu
            where eu.conversa = m.conversa and eu.usuario.id = :usuarioId
              and m.autor.id <> :usuarioId and m.criadaEm > eu.leuEm
            group by m.conversa.id
            """)
    List<Object[]> contarNaoLidas(@Param("usuarioId") Long usuarioId);

    @Query("select m.foto from MensagemModel m where m.conversa.id = :conversaId and m.foto is not null")
    List<String> fotosDaConversa(@Param("conversaId") Long conversaId);

    @Modifying
    @Query("delete from MensagemModel m where m.conversa.id = :conversaId")
    int apagarDaConversa(@Param("conversaId") Long conversaId);

    /** Mensagens que o usuário enviou, para a cópia dos dados (LGPD). */
    List<MensagemModel> findByAutor_IdOrderByIdAsc(Long autorId);
}
