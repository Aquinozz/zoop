package pet_link.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.PrestadorType;
import pet_link.models.Users;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MeResponseDto {
    private Long id;
    private String nome;
    private String email;
    private String role;
    private Long prestadorModelId;
    private String telefone;
    private String servicos;
    private String descricao;
    private String cidade;
    private String bairro;
    private PrestadorType type;
    private String horarioFuncionamento;
    private String fotoUrl;
    /** Só para profissionais: falso quando a mensalidade não está em dia e o painel fica restrito à tela de assinatura. */
    private Boolean assinaturaEmDia;
    /** Falso nas contas criadas pelo Google: a exclusão da conta é confirmada com o Google, não com a senha. */
    private boolean senhaDefinida = true;

    public MeResponseDto(Users user) {
        this.id = user.getId();
        this.nome = user.getNome();
        this.email = user.getEmail();
        this.role = user.getRoles().iterator().next().getNome();
        this.fotoUrl = user.getFotoUrl();
        this.senhaDefinida = !Boolean.FALSE.equals(user.getSenhaDefinida());

        if (user.getPrestador() != null) {
            this.prestadorModelId = user.getPrestador().getId();
            this.telefone = user.getPrestador().getTelefone();
            this.servicos = user.getPrestador().getServicos();
            this.descricao = user.getPrestador().getDescricao();
            this.cidade = user.getPrestador().getCidade();
            this.bairro = user.getPrestador().getBairro();
            this.type = user.getPrestador().getType();
            this.horarioFuncionamento = user.getPrestador().getHorarioFuncionamento();
            this.fotoUrl = user.getPrestador().getFotoUrl();
            this.assinaturaEmDia = AssinaturaStatus.emDia(user.getPrestador().getAssinaturaStatus());
        }
    }
}