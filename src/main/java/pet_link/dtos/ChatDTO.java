package pet_link.dtos;

import java.time.LocalDateTime;

/** Entradas e saídas do chat entre tutor e profissional. */
public final class ChatDTO {

    private ChatDTO() {
    }

    /** `com` é a outra pessoa da conversa. */
    /** `bloqueadaPorMim` diz se foi o próprio usuário quem bloqueou (só ele pode desbloquear). */
    public record Conversa(Long id, ComunidadeDTO.Autor com, String previa, LocalDateTime atualizadaEm, long naoLidas,
                           boolean bloqueada, boolean bloqueadaPorMim) {
    }

    public record Mensagem(Long id, String texto, String foto, LocalDateTime criadaEm, boolean minha) {
    }

    /** O tutor informa `prestadorId`; o profissional informa `tutorId` (de alguém que tem agendamento com ele). */
    public record NovaConversa(Long prestadorId, Long tutorId) {
    }
}
