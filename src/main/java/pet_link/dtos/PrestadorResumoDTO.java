package pet_link.dtos;

import pet_link.enums.PrestadorType;
import pet_link.models.PrestadorModel;
import pet_link.models.Users;

/**
 * O profissional como aparece dentro de um agendamento: só o que as listas mostram. O perfil inteiro (26 campos)
 * se repetia em cada item e era mais da metade da resposta; quem precisa dele (remarcar) busca o perfil à parte.
 */
public record PrestadorResumoDTO(Long id, String nomePrestador, PrestadorType type, String fotoUrl, String email,
                                 String telefone, String bairro, String cidade, Double latitude, Double longitude,
                                 Integer antecedenciaCancelamentoHoras) {

    public static PrestadorResumoDTO de(Users usuario) {
        PrestadorModel perfil = usuario.getPrestador();
        if (perfil == null) return new PrestadorResumoDTO(usuario.getId(), usuario.getNome(), null, null, usuario.getEmail(), null, null, null, null, null, null);
        return new PrestadorResumoDTO(usuario.getId(), usuario.getNome(), perfil.getType(), perfil.getFotoUrl(), usuario.getEmail(),
                perfil.getTelefone(), perfil.getBairro(), perfil.getCidade(), perfil.getLatitude(), perfil.getLongitude(),
                perfil.getAntecedenciaCancelamentoHoras());
    }
}
