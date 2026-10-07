package pet_link.dtos;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Entradas e saídas do chat entre tutor e profissional. */
public final class ChatDTO {

    private ChatDTO() {
    }

    /** `com` é a outra pessoa da conversa. */
    public record Conversa(Long id, ComunidadeDTO.Autor com, String previa, LocalDateTime atualizadaEm, long naoLidas) {
    }

    public record Mensagem(Long id, String texto, String foto, LocalDateTime criadaEm, boolean minha) {
    }

    public record NovaConversa(@NotNull Long prestadorId) {
    }
}
