package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.ChatDTO;
import pet_link.dtos.ComunidadeDTO;
import pet_link.enums.ConversaTipo;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.ConversaModel;
import pet_link.models.MembroModel;
import pet_link.models.MensagemModel;
import pet_link.models.Users;
import pet_link.repositories.ConversaRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.MembroRepository;
import pet_link.repositories.MensagemRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.ImagemUpload;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Grupos de conversa no estilo WhatsApp: quem cria é administrador; administradores editam o grupo,
 * adicionam e removem membros e nomeiam outros administradores. As mensagens passam pelo ChatService.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrupoService {

    private static final int MAX_BUSCA = 30;

    private final ChatService chatService;
    private final ConversaRepository conversaRepository;
    private final MembroRepository membroRepository;
    private final MensagemRepository mensagemRepository;
    private final DenunciaRepository denunciaRepository;
    private final UserRepository userRepository;
    private final ArquivoService arquivoService;
    private final NotificacaoService notificacaoService;

    @Transactional
    public ChatDTO.Conversa criar(String email, ChatDTO.DadosGrupo dados) {
        Users eu = chatService.usuario(email);
        LocalDateTime agora = LocalDateTime.now();
        ConversaModel grupo = new ConversaModel();
        grupo.setTipo(ConversaTipo.GRUPO);
        preencher(grupo, dados);
        grupo.setCriadaEm(agora);
        grupo.setAtualizadaEm(agora);
        grupo = conversaRepository.save(grupo);
        chatService.adicionarMembro(grupo, eu, true);
        log.info("Usuário {} criou o grupo {}", eu.getId(), grupo.getId());
        return chatService.dto(grupo, eu);
    }

    @Transactional
    public ChatDTO.Conversa editar(String email, Long id, ChatDTO.DadosGrupo dados) {
        Users eu = chatService.usuario(email);
        ConversaModel grupo = comoAdmin(id, eu).getConversa();
        preencher(grupo, dados);
        log.info("Usuário {} editou o grupo {}", eu.getId(), id);
        return chatService.dto(grupo, eu);
    }

    @Transactional
    public ChatDTO.Conversa trocarFoto(String email, Long id, MultipartFile foto) {
        Users eu = chatService.usuario(email);
        ConversaModel grupo = comoAdmin(id, eu).getConversa();
        String nome = "g" + grupo.getId() + "-" + UUID.randomUUID() + ImagemUpload.validarEExtensao(foto);
        String url = arquivoService.salvar("grupos", nome, foto);
        arquivoService.removerPorUrl(grupo.getFotoUrl());
        grupo.setFotoUrl(url);
        return chatService.dto(grupo, eu);
    }

    /** Grupos públicos pelo nome; vazio traz os mais movimentados. */
    @Transactional(readOnly = true)
    public List<ChatDTO.GrupoResumo> buscar(String email, String termo) {
        Users eu = chatService.usuario(email);
        List<ConversaModel> grupos = conversaRepository.buscarGruposPublicos(termo == null ? "" : termo.trim(), PageRequest.of(0, MAX_BUSCA));
        if (grupos.isEmpty()) return List.of();
        List<Long> ids = grupos.stream().map(ConversaModel::getId).toList();
        Map<Long, Long> tamanhos = new HashMap<>();
        membroRepository.contarPorConversa(ids).forEach(linha -> tamanhos.put((Long) linha[0], (Long) linha[1]));
        Set<Long> meus = membroRepository.findByUsuario_Id(eu.getId()).stream().map(membro -> membro.getConversa().getId()).collect(Collectors.toSet());
        return grupos.stream()
                .map(grupo -> new ChatDTO.GrupoResumo(grupo.getId(), grupo.getNome(), grupo.getDescricao(), grupo.getFotoUrl(),
                        tamanhos.getOrDefault(grupo.getId(), 0L), meus.contains(grupo.getId())))
                .toList();
    }

    /** Entra num grupo público; entrar de novo só devolve o grupo. */
    @Transactional
    public ChatDTO.Conversa entrar(String email, Long id) {
        Users eu = chatService.usuario(email);
        ConversaModel grupo = grupo(id);
        if (membroRepository.findByConversa_IdAndUsuario_Id(id, eu.getId()).isEmpty()) {
            if (!grupo.isPublico() || grupo.getBloqueadaPor() != null) {
                throw new ForbiddenException("Este grupo é privado: só entra quem um administrador adiciona.");
            }
            chatService.adicionarMembro(grupo, eu, false);
            log.info("Usuário {} entrou no grupo {}", eu.getId(), id);
        }
        return chatService.dto(grupo, eu);
    }

    /** Membros do grupo, administradores primeiro; só quem participa vê. */
    @Transactional(readOnly = true)
    public List<ChatDTO.Membro> membros(String email, Long id) {
        Users eu = chatService.usuario(email);
        if (grupo(id).isOficial()) throw new ForbiddenException("A lista de membros do grupo de avisos não é exibida.");
        chatService.membroDe(id, eu);
        return membroRepository.findByConversa_IdOrderByEntrouEmAsc(id).stream()
                .sorted(Comparator.comparing(MembroModel::isAdmin).reversed())
                .map(membro -> new ChatDTO.Membro(ComunidadeDTO.Autor.de(membro.getUsuario()), membro.isAdmin(), membro.getUsuario().getId().equals(eu.getId())))
                .toList();
    }

    @Transactional
    public ChatDTO.Membro adicionar(String email, Long id, Long usuarioId) {
        Users eu = chatService.usuario(email);
        ConversaModel grupo = comoAdmin(id, eu).getConversa();
        Users novo = userRepository.findById(usuarioId)
                .filter(user -> user.isEnabled() && !ChatService.ehAdmin(user))
                .orElseThrow(() -> new ResourceNotFoundException("Pessoa não encontrada."));
        if (membroRepository.findByConversa_IdAndUsuario_Id(id, novo.getId()).isPresent()) {
            throw new BadRequestException("Essa pessoa já está no grupo.");
        }
        chatService.adicionarMembro(grupo, novo, false);
        log.info("Usuário {} adicionou o usuário {} ao grupo {}", eu.getId(), novo.getId(), id);
        notificacaoService.notificar(novo, ComunidadeDTO.Autor.de(eu).nome() + " adicionou você ao grupo " + grupo.getNome() + ".", "/mensagens?c=" + grupo.getId());
        return new ChatDTO.Membro(ComunidadeDTO.Autor.de(novo), false, false);
    }

    /** Dá ou tira o papel de administrador; o grupo nunca fica sem nenhum. */
    @Transactional
    public void definirAdmin(String email, Long id, Long usuarioId, boolean admin) {
        Users eu = chatService.usuario(email);
        comoAdmin(id, eu);
        MembroModel membro = membroRepository.findByConversa_IdAndUsuario_Id(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Essa pessoa não está no grupo."));
        membro.setAdmin(admin);
        membroRepository.flush();
        if (!membroRepository.existsByConversa_IdAndAdminTrue(id)) {
            throw new BadRequestException("O grupo precisa de pelo menos um administrador. Nomeie outro antes.");
        }
        log.info("Usuário {} {} o usuário {} como administrador do grupo {}", eu.getId(), admin ? "nomeou" : "tirou", usuarioId, id);
    }

    /** Administrador remove alguém, ou o próprio membro sai. */
    @Transactional
    public void remover(String email, Long id, Long usuarioId) {
        Users eu = chatService.usuario(email);
        if (grupo(id).isOficial()) throw new BadRequestException("O grupo de avisos do Zoop não pode ser deixado.");
        if (!usuarioId.equals(eu.getId())) comoAdmin(id, eu);
        MembroModel membro = membroRepository.findByConversa_IdAndUsuario_Id(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Essa pessoa não está no grupo."));
        sair(membro);
        if (usuarioId.equals(eu.getId())) log.info("Usuário {} saiu do grupo {}", eu.getId(), id);
        else log.info("Usuário {} removeu o usuário {} do grupo {}", eu.getId(), usuarioId, id);
    }

    /** Apaga o grupo para todos: mensagens, fotos, membros e as denúncias sobre ele. */
    @Transactional
    public void excluir(String email, Long id) {
        Users eu = chatService.usuario(email);
        apagar(comoAdmin(id, eu).getConversa());
        log.info("Usuário {} excluiu o grupo {}", eu.getId(), id);
    }

    /** Exclusão de conta: sai de todos os grupos (as conversas diretas ficam com a outra pessoa). */
    @Transactional
    public void sairDeTodos(Users usuario) {
        membroRepository.findByUsuario_Id(usuario.getId()).stream()
                .filter(membro -> membro.getConversa().isGrupo())
                .forEach(this::sair);
    }

    /** Coloca no grupo de avisos quem ainda não está (contas criadas depois dele); a equipe fica de fora. */
    @Transactional
    public void garantirNosAvisos(Users usuario) {
        if (ChatService.ehAdmin(usuario)) return;
        conversaRepository.findFirstByOficialTrue()
                .filter(avisos -> membroRepository.findByConversa_IdAndUsuario_Id(avisos.getId(), usuario.getId()).isEmpty())
                .ifPresent(avisos -> chatService.adicionarMembro(avisos, usuario, false));
    }

    /** Avisos já enviados, do mais novo para o mais antigo, para o painel da equipe. */
    @Transactional(readOnly = true)
    public List<ChatDTO.Mensagem> avisos(String email) {
        Users eu = chatService.usuario(email);
        return mensagemRepository.findTop100ByConversa_IdOrderByIdDesc(avisos().getId()).stream()
                .map(mensagem -> new ChatDTO.Mensagem(mensagem.getId(), mensagem.getTexto(), mensagem.getFoto(), mensagem.getCriadaEm(),
                        mensagem.getAutor().getId().equals(eu.getId()), ComunidadeDTO.Autor.de(mensagem.getAutor())))
                .toList();
    }

    /** A equipe publica no grupo de avisos; chega como mensagem não lida para todos. */
    @Transactional
    public ChatDTO.Mensagem publicarAviso(String email, String texto) {
        Users eu = chatService.usuario(email);
        ConversaModel avisos = avisos();
        String limpo = texto.trim();
        MensagemModel mensagem = new MensagemModel();
        mensagem.setConversa(avisos);
        mensagem.setAutor(eu);
        mensagem.setTexto(limpo);
        mensagem.setCriadaEm(LocalDateTime.now());
        avisos.setAtualizadaEm(mensagem.getCriadaEm());
        String previa = "Equipe Zoop: " + limpo;
        avisos.setPrevia(previa.substring(0, Math.min(previa.length(), 120)));
        mensagemRepository.save(mensagem);
        log.info("Aviso publicado por {} no grupo de avisos", eu.getId());
        return new ChatDTO.Mensagem(mensagem.getId(), limpo, null, mensagem.getCriadaEm(), true, ComunidadeDTO.Autor.de(eu));
    }

    private ConversaModel avisos() {
        return conversaRepository.findFirstByOficialTrue().orElseThrow(() -> new ResourceNotFoundException("Grupo de avisos não encontrado."));
    }

    /** Sem ninguém, o grupo é apagado; sem administrador, o membro mais antigo vira um. */
    private void sair(MembroModel membro) {
        ConversaModel grupo = membro.getConversa();
        membroRepository.delete(membro);
        if (grupo.isOficial()) return;
        membroRepository.flush();
        List<MembroModel> restantes = membroRepository.findByConversa_IdOrderByEntrouEmAsc(grupo.getId());
        if (restantes.isEmpty()) {
            apagar(grupo);
        } else if (restantes.stream().noneMatch(MembroModel::isAdmin)) {
            restantes.getFirst().setAdmin(true);
        }
    }

    private void apagar(ConversaModel grupo) {
        mensagemRepository.fotosDaConversa(grupo.getId()).forEach(foto -> arquivoService.removerPorUrl(ArquivoService.PREFIXO_URL + "chat/" + foto));
        arquivoService.removerPorUrl(grupo.getFotoUrl());
        mensagemRepository.apagarDaConversa(grupo.getId());
        denunciaRepository.apagarDaConversa(grupo.getId());
        membroRepository.apagarDaConversa(grupo.getId());
        conversaRepository.apagar(grupo.getId());
    }

    private ConversaModel grupo(Long id) {
        return conversaRepository.findById(id).filter(ConversaModel::isGrupo)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado."));
    }

    private MembroModel comoAdmin(Long id, Users eu) {
        grupo(id);
        MembroModel membro = chatService.membroDe(id, eu);
        if (!membro.isAdmin()) throw new ForbiddenException("Só administradores do grupo podem fazer isso.");
        return membro;
    }

    private static void preencher(ConversaModel grupo, ChatDTO.DadosGrupo dados) {
        grupo.setNome(dados.nome().trim());
        String descricao = dados.descricao() == null ? "" : dados.descricao().trim();
        grupo.setDescricao(descricao.isEmpty() ? null : descricao);
        grupo.setPublico(dados.publico());
    }
}
