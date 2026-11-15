package pet_link.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pet_link.enums.ConversaTipo;

import java.time.LocalDateTime;

/** Entradas e saídas das conversas diretas e dos grupos. */
public final class ChatDTO {

    private ChatDTO() {
    }

    /**
     * Nas diretas, `com` é a outra pessoa e `grupo` é nulo; nos grupos é o contrário.
     * `bloqueadaPorMim` diz se foi o próprio usuário quem bloqueou (só ele pode desbloquear).
     */
    public record Conversa(Long id, ConversaTipo tipo, ComunidadeDTO.Autor com, Grupo grupo, String previa, LocalDateTime atualizadaEm,
                           long naoLidas, boolean bloqueada, boolean bloqueadaPorMim) {
    }

    /** `oficial` é o grupo de avisos do Zoop: só a equipe envia. */
    public record Grupo(String nome, String descricao, String fotoUrl, boolean publico, long membros, boolean souAdmin, boolean oficial) {
    }

    public record Mensagem(Long id, String texto, String foto, LocalDateTime criadaEm, boolean minha, ComunidadeDTO.Autor autor) {
    }

    /** `usuarioId` é a outra pessoa. `prestadorId` e `tutorId` são os nomes antigos do mesmo campo. */
    public record NovaConversa(Long usuarioId, Long prestadorId, Long tutorId) {
        public Long alvo() {
            return usuarioId != null ? usuarioId : prestadorId != null ? prestadorId : tutorId;
        }
    }

    public record DadosGrupo(
            @NotBlank(message = "Dê um nome ao grupo.") @Size(max = 80, message = "O nome pode ter até 80 caracteres.") String nome,
            @Size(max = 500, message = "A descrição pode ter até 500 caracteres.") String descricao,
            boolean publico) {
    }

    /** Grupo público na busca. */
    public record GrupoResumo(Long id, String nome, String descricao, String fotoUrl, long membros, boolean souMembro) {
    }

    public record Membro(ComunidadeDTO.Autor usuario, boolean admin, boolean eu) {
    }

    public record NovoMembro(@NotNull Long usuarioId) {
    }

    public record NovoAviso(@NotBlank(message = "Escreva o aviso.") @Size(max = 2000, message = "O aviso pode ter até 2000 caracteres.") String texto) {
    }
}
