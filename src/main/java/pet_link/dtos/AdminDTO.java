package pet_link.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pet_link.enums.PrestadorType;

/** Saídas do painel do administrador. */
public final class AdminDTO {

    private AdminDTO() {
    }

    public record Resumo(long tutores, long profissionais, long pets, long agendamentos, long agendamentosAguardando,
                         long publicacoes, long denunciasPendentes) {
    }

    public record NovaSenha(@NotBlank @Size(min = 6, max = 72, message = "deve ter entre 6 e 72 caracteres") String senha) {
    }

    /** Dados do profissional que o admin pode corrigir; local muda as coordenadas pela geocodificação. */
    public record EditarProfissional(@NotBlank @Size(max = 120) String nome, @NotNull PrestadorType type,
                                     @Size(max = 30) String telefone, @Size(max = 1000) String descricao,
                                     @NotBlank @Size(max = 120) String cidade, @Size(max = 120) String bairro,
                                     @Size(max = 500) String servicos) {
    }

    /** `papel` é TUTOR, PROFISSIONAL ou ADMIN. */
    /** Motivo da recusa do selo, mostrado ao profissional. */
    public record RecusaVerificacao(@NotBlank @Size(max = 300) String motivo) {
    }

    public record Usuario(Long id, String nome, String email, String papel, boolean ativo) {
    }
}
