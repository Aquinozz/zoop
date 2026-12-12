package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.AppointmentModel;
import pet_link.models.PetModel;
import pet_link.models.PrestadorModel;
import pet_link.models.ReviewModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.ComentarioRepository;
import pet_link.repositories.FavoritoRepository;
import pet_link.repositories.MembroRepository;
import pet_link.repositories.MensagemRepository;
import pet_link.repositories.NotificacaoRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.ReviewRepository;
import pet_link.repositories.SeguidorRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cópia dos dados pessoais em formato estruturado (LGPD, art. 18, II e V): tudo o que a pessoa cadastrou ou fez na Zoop.
 * Fica de fora a senha (só o resumo criptográfico existe) e o que é só de outras pessoas, como as mensagens que elas enviaram.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeusDadosService {

    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final AppointmentRepository appointmentRepository;
    private final ReviewRepository reviewRepository;
    private final MensagemRepository mensagemRepository;
    private final MembroRepository membroRepository;
    private final PostRepository postRepository;
    private final ComentarioRepository comentarioRepository;
    private final SeguidorRepository seguidorRepository;
    private final FavoritoRepository favoritoRepository;
    private final NotificacaoRepository notificacaoRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> exportar(String email) {
        Users u = userRepository.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        Long id = u.getId();

        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("geradoEm", LocalDateTime.now());
        dados.put("conta", mapa("id", id, "nome", u.getNome(), "email", u.getEmail(),
                "tipo", u.getRoles().stream().map(r -> r.getNome()).toList(), "fotoUrl", u.getFotoUrl(), "bio", u.getBio(),
                "cidade", u.getCidade(), "mostrarPets", u.getMostrarPets(), "termosAceitosEm", u.getTermosAceitosEm(),
                "criadaPeloGoogle", Boolean.FALSE.equals(u.getSenhaDefinida())));
        if (u.getPrestador() != null) dados.put("perfilProfissional", profissional(u.getPrestador()));
        dados.put("pets", petRepository.findByTutor_Id(id).stream().map(MeusDadosService::pet).toList());
        dados.put("agendamentosComoTutor", appointmentRepository.findByTutor_Id(id).stream().map(MeusDadosService::agendamento).toList());
        if (u.getPrestador() != null) {
            dados.put("atendimentosComoProfissional", appointmentRepository.findByPrestador_Id(id).stream().map(MeusDadosService::agendamento).toList());
            dados.put("avaliacoesRecebidas", reviewRepository.findByPrestador_User_Id(id).stream().map(MeusDadosService::avaliacao).toList());
        }
        dados.put("avaliacoesFeitas", reviewRepository.findByTutor_Id(id).stream().map(MeusDadosService::avaliacao).toList());
        dados.put("mensagensEnviadas", mensagemRepository.findByAutor_IdOrderByIdAsc(id).stream()
                .map(m -> mapa("conversa", m.getConversa().getId(), "texto", m.getTexto(), "foto", m.getFoto(), "enviadaEm", m.getCriadaEm())).toList());
        dados.put("conversasEGrupos", membroRepository.findByUsuario_Id(id).stream()
                .map(m -> mapa("conversa", m.getConversa().getId(), "tipo", m.getConversa().getTipo(), "nomeDoGrupo", m.getConversa().getNome(),
                        "admin", m.isAdmin(), "entrouEm", m.getEntrouEm())).toList());
        dados.put("publicacoes", postRepository.findByAutor_Id(id).stream()
                .map(p -> mapa("id", p.getId(), "tipo", p.getTipo(), "texto", p.getTexto(), "fotos", List.copyOf(p.getFotos()),
                        "status", p.getStatus(), "criadaEm", p.getCriadoEm())).toList());
        dados.put("comentarios", comentarioRepository.findByAutor_IdOrderByCriadoEmAsc(id).stream()
                .map(c -> mapa("publicacao", c.getPost().getId(), "texto", c.getTexto(), "status", c.getStatus(), "criadoEm", c.getCriadoEm())).toList());
        dados.put("segue", seguidorRepository.findBySeguidor_Id(id).stream().map(s -> mapa("id", s.getSeguido().getId(), "nome", s.getSeguido().getNome())).toList());
        dados.put("seguidores", seguidorRepository.findBySeguido_Id(id).stream().map(s -> mapa("id", s.getSeguidor().getId(), "nome", s.getSeguidor().getNome())).toList());
        dados.put("favoritos", favoritoRepository.findByTutor_IdOrderByCriadoEmDesc(id).stream()
                .map(f -> mapa("profissional", f.getPrestador().getNome(), "id", f.getPrestador().getId(), "desde", f.getCriadoEm())).toList());
        dados.put("notificacoes", notificacaoRepository.findByDestinatario_Id(id, Pageable.unpaged()).stream()
                .map(n -> mapa("texto", n.getTexto(), "criadaEm", n.getCriadaEm(), "lidaEm", n.getLidaEm())).toList());
        log.info("Cópia dos dados gerada para o usuário {}", id);
        return dados;
    }

    private static Map<String, Object> profissional(PrestadorModel p) {
        return mapa("nome", p.getNome(), "tipo", p.getType(), "descricao", p.getDescricao(), "telefone", p.getTelefone(),
                "cidade", p.getCidade(), "bairro", p.getBairro(), "latitude", p.getLatitude(), "longitude", p.getLongitude(),
                "servicos", p.getServicos(), "horarioFuncionamento", p.getHorarioFuncionamento(), "horarios", List.copyOf(p.getHorarios()),
                "precos", List.copyOf(p.getPrecos()), "diasBloqueados", List.copyOf(p.getDiasBloqueados()),
                "prazoDeCancelamentoHoras", p.getAntecedenciaCancelamentoHoras(), "fotoUrl", p.getFotoUrl(), "bannerUrl", p.getBannerUrl(),
                "documento", p.getDocumento(), "crmv", p.getCrmv(), "crmvUf", p.getCrmvUf(), "verificado", p.getVerificado(),
                "assinatura", p.getAssinaturaStatus());
    }

    private static Map<String, Object> pet(PetModel p) {
        return mapa("id", p.getId(), "nome", p.getNome(), "especie", p.getEspecie(), "raca", p.getRaca(), "idade", p.getIdade(),
                "fotoUrl", p.getFotoUrl(), "pesoKg", p.getPesoKg(), "alergias", p.getAlergias(), "medicacao", p.getMedicacao(),
                "cuidados", p.getCuidados(), "vacinas", p.getVacinas().stream().map(v -> mapa("nome", v.getNome(), "data", v.getData())).toList());
    }

    private static Map<String, Object> agendamento(AppointmentModel a) {
        return mapa("id", a.getId(), "dataHora", a.getDataHora(), "duracaoMinutos", a.getDuracaoMinutos(), "status", a.getStatus(),
                "servico", a.getServico(), "pet", a.getPet() == null ? null : a.getPet().getNome(),
                "tutor", a.getTutor() == null ? null : a.getTutor().getNome(),
                "profissional", a.getPrestador() == null ? null : a.getPrestador().getNome(),
                "domiciliar", a.getAtendimentoDomiciliar(), "endereco", a.getEnderecoAtendimento());
    }

    private static Map<String, Object> avaliacao(ReviewModel r) {
        return mapa("nota", r.getNota(), "comentario", r.getComentario(), "criadaEm", r.getDataCriacao(),
                "profissional", r.getPrestador() == null ? null : r.getPrestador().getNome(),
                "tutor", r.getTutor() == null ? null : r.getTutor().getNome(), "resposta", r.getResposta());
    }

    /** Map.of não aceita nulos, e campo vazio também é informação. */
    private static Map<String, Object> mapa(Object... chavesEValores) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < chavesEValores.length; i += 2) m.put((String) chavesEValores[i], chavesEValores[i + 1]);
        return m;
    }
}
