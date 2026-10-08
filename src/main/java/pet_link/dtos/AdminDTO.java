package pet_link.dtos;

/** Saídas do painel do administrador. */
public final class AdminDTO {

    private AdminDTO() {
    }

    public record Resumo(long tutores, long profissionais, long pets, long agendamentos, long agendamentosAguardando,
                         long publicacoes, long denunciasPendentes) {
    }

    /** `papel` é TUTOR, PROFISSIONAL ou ADMIN. */
    public record Usuario(Long id, String nome, String email, String papel) {
    }
}
