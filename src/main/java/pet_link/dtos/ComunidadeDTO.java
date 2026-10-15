package pet_link.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.DecisaoModeracao;
import pet_link.enums.PostTipo;
import pet_link.enums.ReacaoTipo;
import pet_link.models.PetModel;
import pet_link.models.Users;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Entradas e saídas da comunidade. Do autor e do pet só sai o que pode aparecer para outros membros. */
public final class ComunidadeDTO {

    private ComunidadeDTO() {
    }

    /** `tipo` é o tipo de profissional (nulo para tutores); `equipe` marca a administração do Zoop. */
    public record Autor(Long id, String nome, String fotoUrl, String tipo, boolean equipe) {
        public static Autor de(Users user) {
            boolean equipe = user.getRoles().stream().anyMatch(role -> "ROLE_ADMIN".equals(role.getNome()));
            if (user.getPrestador() != null) {
                return new Autor(user.getId(), user.getPrestador().getNome(), user.getPrestador().getFotoUrl(),
                        user.getPrestador().getType().name(), equipe);
            }
            return new Autor(user.getId(), equipe ? "Equipe Zoop" : user.getNome(), user.getFotoUrl(), null, equipe);
        }
    }

    public record Pet(Long id, String nome, String especie, String fotoUrl) {
        public static Pet de(PetModel pet) {
            return pet == null ? null : new Pet(pet.getId(), pet.getNome(), pet.getEspecie(), pet.getFotoUrl());
        }
    }

    /** Perfil visto por outros membros. `pets` vem vazio quando o tutor preferiu não mostrá-los. */
    public record Perfil(Autor autor, String bio, String cidade, List<Pet> pets, boolean mostrarPets, boolean meu,
                         boolean seguindo, long seguidores) {
    }

    public record EditarPerfil(@Size(max = 500) String bio, @Size(max = 120) String cidade, Boolean mostrarPets) {
    }

    public record Post(Long id, String texto, PostTipo tipo, ConteudoStatus status, String motivoModeracao,
                       LocalDateTime criadoEm, Autor autor, Pet pet, List<String> fotos,
                       Map<ReacaoTipo, Long> reacoes, ReacaoTipo minhaReacao, long comentarios, boolean meu,
                       boolean salvo, LocalDateTime editadoEm) {
    }

    /** Qual lista de publicações mostrar. Vale o primeiro que estiver preenchido: meus, salvos, seguindo, busca, autor, tipo. */
    public record Filtro(PostTipo tipo, boolean meus, Long autorId, String q, boolean salvos, boolean seguindo) {
    }

    public record EditarPost(@NotBlank @Size(max = 2000) String texto, @NotNull PostTipo tipo) {
    }

    public record Comentario(Long id, String texto, LocalDateTime criadoEm, Autor autor, boolean meu) {
    }

    public record NovoComentario(@NotBlank @Size(max = 1000) String texto) {
    }

    public record Reacao(@NotNull ReacaoTipo tipo) {
    }

    /** Informe só um: `postId`, `comentarioId` ou `conversaId`. */
    public record NovaDenuncia(Long postId, Long comentarioId, Long conversaId, @NotBlank @Size(max = 500) String motivo) {
    }

    /**
     * Item da fila de moderação: o conteúdo denunciado e quem o escreveu.
     * Numa conversa, `autor` é a pessoa denunciada e `texto` a prévia; as mensagens vêm de /moderacao/denuncias/{id}/mensagens.
     */
    public record Denuncia(Long id, String motivo, LocalDateTime criadaEm, String denunciante,
                           Long postId, Long comentarioId, Long conversaId, String texto, List<String> fotos, Autor autor) {
    }

    /** Mensagem de uma conversa denunciada, como o moderador a vê. */
    public record MensagemDenunciada(Long id, String autor, String texto, String foto, LocalDateTime criadaEm) {
    }

    public record Decisao(@NotNull DecisaoModeracao decisao, @Size(max = 500) String motivo) {
    }
}
