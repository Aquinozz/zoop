package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.ChatDTO;
import pet_link.dtos.ComunidadeDTO;
import pet_link.enums.ConversaTipo;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.ArquivoModel;
import pet_link.models.ConversaModel;
import pet_link.models.MembroModel;
import pet_link.models.MensagemModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.ConversaRepository;
import pet_link.repositories.MembroRepository;
import pet_link.repositories.MensagemRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.ImagemUpload;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int MAX_TEXTO = 2000;
    private static final int MAX_PREVIA = 120;
    /** Pasta das fotos do chat; fica fora do acesso público de /uploads. */
    private static final String PASTA = "chat";
    /** Só nomes gerados aqui (UUID + extensão), o que também impede caminhos como "../". */
    private static final Pattern ARQUIVO = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png|webp)");

    private final ConversaRepository conversaRepository;
    private final MembroRepository membroRepository;
    private final MensagemRepository mensagemRepository;
    private final UserRepository userRepository;
    private final ArquivoService arquivoService;
    private final AppointmentRepository appointmentRepository;

    @Transactional(readOnly = true)
    public List<ChatDTO.Conversa> conversas(String email) {
        Users eu = usuario(email);
        List<MembroModel> minhas = membroRepository.findDoUsuario(eu.getId());
        List<Long> ids = minhas.stream().map(membro -> membro.getConversa().getId()).toList();
        if (ids.isEmpty()) return List.of();

        Map<Long, Long> naoLidas = naoLidasPorConversa(eu);
        // Três consultas para a lista inteira: a outra pessoa das diretas e o tamanho dos grupos.
        List<Long> diretas = minhas.stream().map(MembroModel::getConversa).filter(conversa -> !conversa.isGrupo()).map(ConversaModel::getId).toList();
        Map<Long, Users> outros = new HashMap<>();
        if (!diretas.isEmpty()) {
            membroRepository.findByConversa_IdInAndUsuario_IdNot(diretas, eu.getId())
                    .forEach(membro -> outros.put(membro.getConversa().getId(), membro.getUsuario()));
        }
        List<Long> grupos = minhas.stream().map(MembroModel::getConversa).filter(ConversaModel::isGrupo).map(ConversaModel::getId).toList();
        Map<Long, Long> tamanhos = new HashMap<>();
        if (!grupos.isEmpty()) membroRepository.contarPorConversa(grupos).forEach(linha -> tamanhos.put((Long) linha[0], (Long) linha[1]));

        return minhas.stream()
                .map(membro -> paraDTO(membro, outros.get(membro.getConversa().getId()), tamanhos.getOrDefault(membro.getConversa().getId(), 0L),
                        naoLidas.getOrDefault(membro.getConversa().getId(), 0L)))
                .toList();
    }

    /**
     * Abre (ou reabre) a conversa direta com outra pessoa. Tutores escrevem para profissionais que estão
     * atendendo; profissionais escrevem para tutores só se eles têm agendamento com eles; entre tutores e
     * entre profissionais, a conversa é livre. Quem não quer receber mensagens de alguém bloqueia a conversa.
     */
    @Transactional
    public ChatDTO.Conversa iniciar(String email, Long usuarioId) {
        Users eu = usuario(email);
        if (usuarioId == null) throw new BadRequestException("Informe com quem é a conversa.");
        if (usuarioId.equals(eu.getId())) throw new BadRequestException("Você não pode abrir uma conversa com você mesmo.");
        Users outro = userRepository.findById(usuarioId)
                .filter(user -> user.isEnabled() && !ehAdmin(user))
                .orElseThrow(() -> new ResourceNotFoundException("Pessoa não encontrada."));
        String chave = Math.min(eu.getId(), outro.getId()) + "-" + Math.max(eu.getId(), outro.getId());

        ConversaModel conversa = conversaRepository.findByChave(chave).orElse(null);
        if (conversa == null) {
            if (eu.getPrestador() != null && outro.getPrestador() == null
                    && !appointmentRepository.existsByTutor_IdAndPrestador_Id(outro.getId(), eu.getId())) {
                throw new ForbiddenException("Você só pode iniciar conversa com tutores que têm agendamento com você.");
            }
            if (eu.getPrestador() == null && outro.getPrestador() != null && !outro.getPrestador().recebeAtendimentos()) {
                throw new BadRequestException("Este profissional não está recebendo mensagens no momento.");
            }
            LocalDateTime agora = LocalDateTime.now();
            conversa = new ConversaModel();
            conversa.setTipo(ConversaTipo.DIRETA);
            conversa.setChave(chave);
            conversa.setCriadaEm(agora);
            conversa.setAtualizadaEm(agora);
            conversa = conversaRepository.save(conversa);
            adicionarMembro(conversa, eu, false);
            adicionarMembro(conversa, outro, false);
            log.info("Usuário {} abriu a conversa {} com o usuário {}", eu.getId(), conversa.getId(), outro.getId());
        }
        return dto(conversa, eu);
    }

    /** Bloqueia a conversa direta para os dois lados, ou desbloqueia (só quem bloqueou). */
    @Transactional
    public ChatDTO.Conversa definirBloqueio(String email, Long conversaId, boolean bloquear) {
        Users eu = usuario(email);
        ConversaModel conversa = membroDe(conversaId, eu).getConversa();
        if (conversa.isGrupo()) throw new BadRequestException("Para não receber mensagens de um grupo, saia dele.");
        if (bloquear) {
            if (conversa.getBloqueadaPor() == null) conversa.setBloqueadaPor(eu);
        } else if (conversa.getBloqueadaPor() != null) {
            if (!conversa.getBloqueadaPor().getId().equals(eu.getId())) {
                throw new ForbiddenException("Só quem bloqueou a conversa pode desbloquear.");
            }
            conversa.setBloqueadaPor(null);
        }
        log.info("Usuário {} {} a conversa {}", eu.getId(), bloquear ? "bloqueou" : "desbloqueou", conversaId);
        return dto(conversa, eu);
    }

    /**
     * Mensagens depois de `depoisDe`, ou as mais recentes quando ele é nulo; ler marca a conversa como lida.
     */
    @Transactional
    public List<ChatDTO.Mensagem> mensagens(String email, Long conversaId, Long depoisDe) {
        Users eu = usuario(email);
        MembroModel membro = membroDe(conversaId, eu);
        List<MensagemModel> lista = depoisDe != null
                ? mensagemRepository.findByConversa_IdAndIdGreaterThanOrderByIdAsc(conversaId, depoisDe)
                : mensagemRepository.findTop100ByConversa_IdOrderByIdDesc(conversaId).reversed();
        membro.setLeuEm(LocalDateTime.now());
        return lista.stream().map(mensagem -> paraDTO(mensagem, eu)).toList();
    }

    @Transactional
    public ChatDTO.Mensagem enviar(String email, Long conversaId, String texto, MultipartFile foto) {
        Users eu = usuario(email);
        MembroModel membro = membroDe(conversaId, eu);
        ConversaModel conversa = membro.getConversa();
        if (conversa.getBloqueadaPor() != null) throw new ForbiddenException("Esta conversa está bloqueada e não aceita novas mensagens.");
        if (conversa.isOficial()) throw new ForbiddenException("Só a equipe do Zoop envia mensagens no grupo de avisos.");
        String limpo = texto == null ? "" : texto.trim();
        boolean temFoto = foto != null && !foto.isEmpty();
        if (limpo.isEmpty() && !temFoto) throw new BadRequestException("Escreva uma mensagem ou envie uma foto.");
        if (limpo.length() > MAX_TEXTO) throw new BadRequestException("A mensagem pode ter até " + MAX_TEXTO + " caracteres.");

        MensagemModel mensagem = new MensagemModel();
        mensagem.setConversa(conversa);
        mensagem.setAutor(eu);
        mensagem.setTexto(limpo.isEmpty() ? null : limpo);
        mensagem.setCriadaEm(LocalDateTime.now());
        if (temFoto) {
            String nome = UUID.randomUUID() + ImagemUpload.validarEExtensao(foto);
            arquivoService.salvar(PASTA, nome, foto);
            mensagem.setFoto(nome);
        }

        String previa = limpo.isEmpty() ? "Foto" : limpo.substring(0, Math.min(limpo.length(), MAX_PREVIA));
        if (conversa.isGrupo()) previa = (eu.getPrestador() != null ? eu.getPrestador().getNome() : eu.getNome()) + ": " + previa;
        conversa.setAtualizadaEm(mensagem.getCriadaEm());
        conversa.setPrevia(previa.substring(0, Math.min(previa.length(), MAX_PREVIA)));
        membro.setLeuEm(mensagem.getCriadaEm());
        MensagemModel salva = mensagemRepository.save(mensagem);
        log.debug("Mensagem {} enviada na conversa {} pelo usuário {} (foto: {})", salva.getId(), conversaId, eu.getId(), temFoto);
        return paraDTO(salva, eu);
    }

    @Transactional(readOnly = true)
    public long naoLidas(String email) {
        return naoLidasPorConversa(usuario(email)).values().stream().mapToLong(Long::longValue).sum();
    }

    /** A foto só sai para quem participa da conversa em que ela foi enviada. */
    @Transactional(readOnly = true)
    public ArquivoModel midia(String email, String arquivo) {
        if (!ARQUIVO.matcher(arquivo).matches()) throw new ResourceNotFoundException("Arquivo não encontrado.");
        MensagemModel mensagem = mensagemRepository.findByFoto(arquivo).orElseThrow(() -> new ResourceNotFoundException("Arquivo não encontrado."));
        membroDe(mensagem.getConversa().getId(), usuario(email));
        return arquivoService.ler(PASTA + "/" + arquivo).orElseThrow(() -> new ResourceNotFoundException("Arquivo não encontrado."));
    }

    /** A conversa vista por um membro, buscando o que a lista monta em lote. */
    ChatDTO.Conversa dto(ConversaModel conversa, Users eu) {
        MembroModel membro = membroDe(conversa.getId(), eu);
        Users outro = conversa.isGrupo() ? null : membroRepository.findByConversa_IdInAndUsuario_IdNot(List.of(conversa.getId()), eu.getId())
                .stream().findFirst().map(MembroModel::getUsuario).orElse(null);
        long membros = conversa.isGrupo() ? membroRepository.countByConversa_Id(conversa.getId()) : 2;
        return paraDTO(membro, outro, membros, naoLidasPorConversa(eu).getOrDefault(conversa.getId(), 0L));
    }

    /** Participação do usuário; 404 se a conversa não existe, 403 se ele não está nela. */
    MembroModel membroDe(Long conversaId, Users eu) {
        if (!conversaRepository.existsById(conversaId)) throw new ResourceNotFoundException("Conversa não encontrada.");
        return membroRepository.findByConversa_IdAndUsuario_Id(conversaId, eu.getId())
                .orElseThrow(() -> new ForbiddenException("Você não participa desta conversa."));
    }

    MembroModel adicionarMembro(ConversaModel conversa, Users usuario, boolean admin) {
        LocalDateTime agora = LocalDateTime.now();
        MembroModel membro = new MembroModel();
        membro.setConversa(conversa);
        membro.setUsuario(usuario);
        membro.setAdmin(admin);
        membro.setLeuEm(agora);
        membro.setEntrouEm(agora);
        return membroRepository.save(membro);
    }

    Users usuario(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    static boolean ehAdmin(Users user) {
        return user.getRoles().stream().anyMatch(role -> "ROLE_ADMIN".equals(role.getNome()));
    }

    private Map<Long, Long> naoLidasPorConversa(Users eu) {
        Map<Long, Long> porConversa = new HashMap<>();
        mensagemRepository.contarNaoLidas(eu.getId()).forEach(linha -> porConversa.put((Long) linha[0], (Long) linha[1]));
        return porConversa;
    }

    private ChatDTO.Conversa paraDTO(MembroModel eu, Users outro, long membros, long naoLidas) {
        ConversaModel conversa = eu.getConversa();
        Users bloqueou = conversa.getBloqueadaPor();
        ChatDTO.Grupo grupo = conversa.isGrupo()
                ? new ChatDTO.Grupo(conversa.getNome(), conversa.getDescricao(), conversa.getFotoUrl(), conversa.isPublico(), membros, eu.isAdmin(), conversa.isOficial())
                : null;
        return new ChatDTO.Conversa(conversa.getId(), conversa.getTipo(), outro != null ? ComunidadeDTO.Autor.de(outro) : null, grupo,
                conversa.getPrevia(), conversa.getAtualizadaEm(), naoLidas,
                bloqueou != null, bloqueou != null && bloqueou.getId().equals(eu.getUsuario().getId()));
    }

    private ChatDTO.Mensagem paraDTO(MensagemModel mensagem, Users eu) {
        return new ChatDTO.Mensagem(mensagem.getId(), mensagem.getTexto(), mensagem.getFoto(), mensagem.getCriadaEm(),
                mensagem.getAutor().getId().equals(eu.getId()), ComunidadeDTO.Autor.de(mensagem.getAutor()));
    }
}
