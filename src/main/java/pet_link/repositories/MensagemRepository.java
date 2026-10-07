package pet_link.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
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
            select m.conversa.id, count(m) from MensagemModel m
            where m.autor.id <> :usuarioId
              and ((m.conversa.tutor.id = :usuarioId and m.criadaEm > m.conversa.tutorLeuEm)
                or (m.conversa.prestador.id = :usuarioId and m.criadaEm > m.conversa.prestadorLeuEm))
            group by m.conversa.id
            """)
    List<Object[]> contarNaoLidas(@Param("usuarioId") Long usuarioId);
}
