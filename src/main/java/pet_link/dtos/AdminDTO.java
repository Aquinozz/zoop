package pet_link.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Saídas do painel do administrador. */
public final class AdminDTO {

    private AdminDTO() {
    }

    public record Resumo(long tutores, long profissionais, long pets, long agendamentos, long agendamentosAguardando,
                         long publicacoes, long denunciasPendentes) {
    }

    public record NovaSenha(@NotBlank @Size(min = 6, max = 72, message = "deve ter entre 6 e 72 caracteres") String senha) {
    }

    /** `papel` é TUTOR, PROFISSIONAL ou ADMIN. */
    public record Usuario(Long id, String nome, String email, String papel, boolean ativo) {
    }
}
