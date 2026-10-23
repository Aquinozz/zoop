package pet_link.dtos;

import pet_link.enums.NotificacaoTipo;
import pet_link.models.NotificacaoModel;

import java.time.LocalDateTime;

public record NotificacaoDTO(Long id, NotificacaoTipo tipo, String texto, String link, LocalDateTime criadaEm, boolean lida) {
    public NotificacaoDTO(NotificacaoModel notificacao) {
        this(notificacao.getId(), notificacao.getTipo(), notificacao.getTexto(), notificacao.getLink(), notificacao.getCriadaEm(), notificacao.getLidaEm() != null);
    }
}
