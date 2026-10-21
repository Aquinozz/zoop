package pet_link.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pet_link.models.NotificacaoModel;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificacaoRepository extends JpaRepository<NotificacaoModel, Long> {

    List<NotificacaoModel> findTop30ByDestinatario_IdOrderByCriadaEmDesc(Long destinatarioId);

    Page<NotificacaoModel> findByDestinatario_Id(Long destinatarioId, Pageable pageable);

    long countByDestinatario_IdAndLidaEmIsNull(Long destinatarioId);

    long deleteByIdAndDestinatario_Id(Long id, Long destinatarioId);

    @Modifying
    @Query("delete from NotificacaoModel n where n.destinatario.id = :destinatarioId")
    int apagarTodas(@Param("destinatarioId") Long destinatarioId);

    @Modifying
    @Query("update NotificacaoModel n set n.lidaEm = :agora where n.destinatario.id = :destinatarioId and n.lidaEm is null")
    int marcarTodasLidas(@Param("destinatarioId") Long destinatarioId, @Param("agora") LocalDateTime agora);
}
