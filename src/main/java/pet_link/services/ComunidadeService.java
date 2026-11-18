package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.ComunidadeDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.DecisaoModeracao;
import pet_link.enums.PostTipo;
import pet_link.enums.ReacaoTipo;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.ArquivoModel;
import pet_link.models.ComentarioModel;
import pet_link.models.ConversaModel;
import pet_link.models.MembroModel;
import pet_link.models.MensagemModel;
import pet_link.models.DenunciaModel;
import pet_link.models.PostModel;
import pet_link.models.ReacaoModel;
import pet_link.models.SalvoModel;
import pet_link.models.SeguidorModel;
import pet_link.models.Users;
import pet_link.repositories.ComentarioRepository;
import pet_link.repositories.ConversaRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.MembroRepository;
import pet_link.repositories.MensagemRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.ReacaoRepository;
import pet_link.repositories.SalvoRepository;
import pet_link.repositories.SeguidorRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.ImagemUpload;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class ComunidadeService {

    private static final int MAX_FOTOS = 4;
    /** Pasta das fotos da comunidade; fica fora do acesso público de /uploads. */
    private static final String PASTA = "comunidade";
    private static final int MAX_TEXTO = 2000;
    private static final int MAX_PAGINA = 50;
    /** Só nomes gerados aqui (UUID + extensão), o que também impede caminhos como "../". */
    private static final Pattern ARQUIVO = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png|webp)");

    private final PostRepository postRepository;
    private final ComentarioRepository comentarioRepository;
    private final ReacaoRepository reacaoRepository;
    private final DenunciaRepository denunciaRepository;
    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final ArquivoService arquivoService;
    private final NotificacaoService notificacaoService;
    private final SalvoRepository salvoRepository;
    private final SeguidorRepository seguidorRepository;
    private final ConversaRepository conversaRepository;
    private final MensagemRepository mensagemRepository;
    private final MembroRepository membroRepository;


    @Transactional(readOnly = true)
    public PaginaDTO<ComunidadeDTO.Post> listar(String email, ComunidadeDTO.Filtro filtro, int page, int size) {
        Users eu = usuario(email);
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGINA), Sort.by(Sort.Direction.DESC, "criadoEm"));
        String q = filtro.q() == null ? "" : filtro.q().trim();
        Page<PostModel> posts = filtro.meus() ? postRepository.findDoAutor(eu.getId(), pageable)
                // A consulta de salvos já vem ordenada pela data da publicação.
                : filtro.salvos() ? salvoRepository.findPostsSalvos(eu.getId(), PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()))
                : filtro.seguindo() ? postRepository.findDeQuemSegue(eu.getId(), pageable)
                : !q.isEmpty() ? postRepository.buscar(q, pageable)
                : filtro.autorId() != null ? postRepository.findByAutor_IdAndStatus(filtro.autorId(), ConteudoStatus.PUBLICADO, pageable)
                : filtro.tipo() != null ? postRepository.findByStatusAndTipo(ConteudoStatus.PUBLICADO, filtro.tipo(), pageable)
                : postRepository.findByStatus(ConteudoStatus.PUBLICADO, pageable);

        List<Long> ids = posts.getContent().stream().map(PostModel::getId).toList();
        Map<Long, Long> comentarios = new HashMap<>();
        Map<Long, Map<ReacaoTipo, Long>> reacoes = new HashMap<>();
        Map<Long, ReacaoTipo> minhas = new HashMap<>();
        Set<Long> salvos = new HashSet<>();
        if (!ids.isEmpty()) {
            salvos.addAll(salvoRepository.findIdsSalvos(eu.getId(), ids));
            comentarioRepository.contarPorPost(ids).forEach(linha -> comentarios.put((Long) linha[0], (Long) linha[1]));
            for (ReacaoModel reacao : reacaoRepository.findByPost_IdIn(ids)) {
                Long postId = reacao.getPost().getId();
                reacoes.computeIfAbsent(postId, id -> new EnumMap<>(ReacaoTipo.class)).merge(reacao.getTipo(), 1L, Long::sum);
                if (reacao.getUsuario().getId().equals(eu.getId())) minhas.put(postId, reacao.getTipo());
            }
        }
        return PaginaDTO.de(posts, post -> paraDTO(post, eu, reacoes.getOrDefault(post.getId(), Map.of()),
                minhas.get(post.getId()), comentarios.getOrDefault(post.getId(), 0L), salvos.contains(post.getId())));
    }

    /** Perfil de um membro; `id` nulo devolve o do próprio usuário. */
    @Transactional(readOnly = true)
    public ComunidadeDTO.Perfil perfil(String email, Long id) {
        Users eu = usuario(email);
        Users dono = id == null || id.equals(eu.getId()) ? eu
                : userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Perfil não encontrado."));
        boolean meu = dono.getId().equals(eu.getId());
        boolean mostrarPets = !Boolean.FALSE.equals(dono.getMostrarPets());
        List<ComunidadeDTO.Pet> pets = meu || mostrarPets
                ? petRepository.findByTutor_Id(dono.getId()).stream().map(ComunidadeDTO.Pet::de).toList()
                : List.of();
        // Profissionais se apresentam pelo perfil profissional, que já tem descrição e local.
        boolean profissional = dono.getPrestador() != null;
        return new ComunidadeDTO.Perfil(ComunidadeDTO.Autor.de(dono),
                profissional ? dono.getPrestador().getDescricao() : dono.getBio(),
                profissional ? dono.getPrestador().getCidade() : dono.getCidade(),
                pets, mostrarPets, meu,
                !meu && seguidorRepository.existsBySeguidor_IdAndSeguido_Id(eu.getId(), dono.getId()),
                seguidorRepository.countBySeguido_Id(dono.getId()));
    }

    /** Passa a seguir (ou deixa de seguir) um membro, para ver as publicações dele na aba "Seguindo". */
    @Transactional
    public void seguir(String email, Long usuarioId, boolean seguir) {
        Users eu = usuario(email);
        if (eu.getId().equals(usuarioId)) throw new BadRequestException("Você não pode seguir a si mesmo.");
        var existente = seguidorRepository.findBySeguidor_IdAndSeguido_Id(eu.getId(), usuarioId);
        if (!seguir) {
            existente.ifPresent(seguidorRepository::delete);
        } else if (existente.isEmpty()) {
            SeguidorModel novo = new SeguidorModel();
            novo.setSeguidor(eu);
            novo.setSeguido(userRepository.findById(usuarioId).orElseThrow(() -> new ResourceNotFoundException("Perfil não encontrado.")));
            seguidorRepository.save(novo);
        }
    }

    /** Guarda (ou tira dos salvos) uma publicação. */
    @Transactional
    public void salvar(String email, Long postId, boolean salvar) {
        Users eu = usuario(email);
        var existente = salvoRepository.findByPost_IdAndUsuario_Id(postId, eu.getId());
        if (!salvar) {
            existente.ifPresent(salvoRepository::delete);
        } else if (existente.isEmpty()) {
            SalvoModel novo = new SalvoModel();
            novo.setPost(postPublicado(postId));
            novo.setUsuario(eu);
            salvoRepository.save(novo);
        }
    }

    /** Só o autor edita, e só o texto e o tipo de uma publicação que está no ar; a edição fica registrada. */
    @Transactional
    public ComunidadeDTO.Post editar(String email, Long postId, ComunidadeDTO.EditarPost dto) {
        Users eu = usuario(email);
        PostModel post = postPublicado(postId);
        if (!post.getAutor().getId().equals(eu.getId())) throw new ForbiddenException("Só o autor pode editar a publicação.");
        post.setTexto(dto.texto().trim());
        post.setTipo(dto.tipo());
        post.setEditadoEm(LocalDateTime.now());
        return paraDTO(post, eu, Map.of(), null, 0, salvoRepository.findByPost_IdAndUsuario_Id(postId, eu.getId()).isPresent());
    }

    @Transactional
    public ComunidadeDTO.Perfil editarPerfil(String email, ComunidadeDTO.EditarPerfil dto) {
        Users eu = usuario(email);
        if (eu.getPrestador() != null) throw new BadRequestException("Profissionais editam a apresentação pelo perfil profissional.");
        eu.setBio(dto.bio() == null || dto.bio().isBlank() ? null : dto.bio().trim());
        eu.setCidade(dto.cidade() == null || dto.cidade().isBlank() ? null : dto.cidade().trim());
        if (dto.mostrarPets() != null) eu.setMostrarPets(dto.mostrarPets());
        return perfil(email, null);
    }

    @Transactional
    public ComunidadeDTO.Post criar(String email, String texto, PostTipo tipo, Long petId, List<MultipartFile> fotos) {
        Users eu = usuario(email);
        if (texto == null || texto.isBlank()) throw new BadRequestException("Escreva algo para publicar.");
        if (texto.length() > MAX_TEXTO) throw new BadRequestException("A publicação pode ter até " + MAX_TEXTO + " caracteres.");
        List<MultipartFile> arquivos = fotos == null ? List.of() : fotos.stream().filter(foto -> !foto.isEmpty()).toList();
        if (arquivos.size() > MAX_FOTOS) throw new BadRequestException("Envie até " + MAX_FOTOS + " fotos por publicação.");

        PostModel post = new PostModel();
        post.setAutor(eu);
        post.setTexto(texto.trim());
        post.setTipo(tipo != null ? tipo : PostTipo.RELATO);
        post.setCriadoEm(LocalDateTime.now());
        if (petId != null) {
            post.setPet(petRepository.findByIdAndTutor_Id(petId, eu.getId())
                    .orElseThrow(() -> new ForbiddenException("O pet informado não pertence à sua conta.")));
        }

        // Valida todas antes de gravar a primeira, para não deixar arquivos soltos se uma for recusada.
        List<String> extensoes = arquivos.stream().map(ImagemUpload::validarEExtensao).toList();
        for (int i = 0; i < arquivos.size(); i++) {
            String nome = UUID.randomUUID() + extensoes.get(i);
            arquivoService.salvar(PASTA, nome, arquivos.get(i));
            post.getFotos().add(nome);
        }

        PostModel salvo = postRepository.save(post);
        log.info("Usuário {} publicou o post {} ({} foto(s))", eu.getId(), salvo.getId(), arquivos.size());
        return paraDTO(salvo, eu, Map.of(), null, 0, false);
    }

    @Transactional
    public void excluirPost(String email, Long id) {
        Users eu = usuario(email);
        PostModel post = postRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Publicação não encontrada."));
        exigirAutorOuAdmin(eu, post.getAutor());
        post.setStatus(ConteudoStatus.REMOVIDO);
        log.info("Post {} removido pelo usuário {}", id, eu.getId());
    }

    @Transactional(readOnly = true)
    public List<ComunidadeDTO.Comentario> comentarios(String email, Long postId) {
        Users eu = usuario(email);
        postVisivel(postId, eu);
        return comentarioRepository.findByPost_IdAndStatusOrderByCriadoEmAsc(postId, ConteudoStatus.PUBLICADO).stream()
                .map(comentario -> paraDTO(comentario, eu)).toList();
    }

    @Transactional
    public ComunidadeDTO.Comentario comentar(String email, Long postId, String texto) {
        Users eu = usuario(email);
        ComentarioModel comentario = new ComentarioModel();
        comentario.setPost(postPublicado(postId));
        comentario.setAutor(eu);
        comentario.setTexto(texto.trim());
        comentario.setCriadoEm(LocalDateTime.now());
        Users autorDoPost = comentario.getPost().getAutor();
        if (!autorDoPost.getId().equals(eu.getId())) {
            notificacaoService.notificar(autorDoPost, ComunidadeDTO.Autor.de(eu).nome() + " comentou na sua publicação.", "/comunidade");
        }
        return paraDTO(comentarioRepository.save(comentario), eu);
    }

    @Transactional
    public void excluirComentario(String email, Long id) {
        Users eu = usuario(email);
        ComentarioModel comentario = comentarioRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Comentário não encontrado."));
        exigirAutorOuAdmin(eu, comentario.getAutor());
        comentario.setStatus(ConteudoStatus.REMOVIDO);
        log.info("Comentário {} removido pelo usuário {}", id, eu.getId());
    }

    /** Uma reação por pessoa em cada publicação: reagir de novo troca o tipo. */
    @Transactional
    public void reagir(String email, Long postId, ReacaoTipo tipo) {
        Users eu = usuario(email);
        PostModel post = postPublicado(postId);
        ReacaoModel reacao = reacaoRepository.findByPost_IdAndUsuario_Id(postId, eu.getId()).orElseGet(() -> {
            ReacaoModel nova = new ReacaoModel();
            nova.setPost(post);
            nova.setUsuario(eu);
            return nova;
        });
        reacao.setTipo(tipo);
        reacaoRepository.save(reacao);
    }

    @Transactional
    public void removerReacao(String email, Long postId) {
        reacaoRepository.findByPost_IdAndUsuario_Id(postId, usuario(email).getId()).ifPresent(reacaoRepository::delete);
    }

    @Transactional
    public void denunciar(String email, ComunidadeDTO.NovaDenuncia dto) {
        Users eu = usuario(email);
        long alvos = Stream.of(dto.postId(), dto.comentarioId(), dto.conversaId()).filter(Objects::nonNull).count();
        if (alvos != 1) throw new BadRequestException("Informe a publicação, o comentário ou a conversa denunciada.");
        DenunciaModel denuncia = new DenunciaModel();
        if (dto.conversaId() != null) {
            if (denunciaRepository.existsByDenunciante_IdAndConversa_IdAndResolvidaEmIsNull(eu.getId(), dto.conversaId())) return;
            ConversaModel conversa = conversaRepository.findById(dto.conversaId())
                    .filter(item -> !item.isOficial())
                    .filter(item -> membroRepository.findByConversa_IdAndUsuario_Id(item.getId(), eu.getId()).isPresent())
                    .orElseThrow(() -> new ResourceNotFoundException("Conversa não encontrada."));
            denuncia.setConversa(conversa);
        } else if (dto.postId() != null) {
            if (denunciaRepository.existsByDenunciante_IdAndPost_IdAndResolvidaEmIsNull(eu.getId(), dto.postId())) return;
            denuncia.setPost(postPublicado(dto.postId()));
        } else {
            if (denunciaRepository.existsByDenunciante_IdAndComentario_IdAndResolvidaEmIsNull(eu.getId(), dto.comentarioId())) return;
            denuncia.setComentario(comentarioRepository.findById(dto.comentarioId())
                    .filter(comentario -> comentario.getStatus() == ConteudoStatus.PUBLICADO)
                    .orElseThrow(() -> new ResourceNotFoundException("Comentário não encontrado.")));
        }
        denuncia.setDenunciante(eu);
        denuncia.setMotivo(dto.motivo().trim());
        denuncia.setCriadaEm(LocalDateTime.now());
        denunciaRepository.save(denuncia);
        log.info("Denúncia {} registrada pelo usuário {}", denuncia.getId(), eu.getId());
    }

    @Transactional(readOnly = true)
    public List<ComunidadeDTO.Denuncia> filaDeModeracao() {
        return denunciaRepository.findByResolvidaEmIsNullOrderByCriadaEmAsc().stream().map(denuncia -> {
            PostModel post = denuncia.getPost();
            ComentarioModel comentario = denuncia.getComentario();
            ConversaModel conversa = denuncia.getConversa();
            if (conversa != null) {
                return new ComunidadeDTO.Denuncia(denuncia.getId(), denuncia.getMotivo(), denuncia.getCriadaEm(),
                        denuncia.getDenunciante().getNome(), null, null, conversa.getId(),
                        conversa.isGrupo() ? "Grupo " + conversa.getNome() + ": " + conversa.getPrevia() : conversa.getPrevia(), List.of(),
                        responsaveis(conversa, denuncia.getDenunciante()).stream().findFirst().map(ComunidadeDTO.Autor::de).orElse(null));
            }
            return new ComunidadeDTO.Denuncia(denuncia.getId(), denuncia.getMotivo(), denuncia.getCriadaEm(),
                    denuncia.getDenunciante().getNome(),
                    post != null ? post.getId() : comentario.getPost().getId(),
                    comentario != null ? comentario.getId() : null,
                    null,
                    post != null ? post.getTexto() : comentario.getTexto(),
                    post != null ? List.copyOf(post.getFotos()) : List.of(),
                    ComunidadeDTO.Autor.de(post != null ? post.getAutor() : comentario.getAutor()));
        }).toList();
    }

    /** Aplica a decisão ao conteúdo e encerra todas as denúncias pendentes sobre ele. */
    @Transactional
    public void decidir(String email, Long denunciaId, DecisaoModeracao decisao, String motivo) {
        Users moderador = usuario(email);
        DenunciaModel denuncia = denunciaRepository.findById(denunciaId)
                .filter(item -> item.getResolvidaEm() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Denúncia não encontrada ou já resolvida."));
        if (decisao != DecisaoModeracao.MANTER && (motivo == null || motivo.isBlank())) {
            throw new BadRequestException("Informe o motivo da decisão; ele é mostrado ao autor.");
        }
        ConteudoStatus novoStatus = decisao == DecisaoModeracao.OCULTAR ? ConteudoStatus.OCULTO : ConteudoStatus.REMOVIDO;

        List<DenunciaModel> pendentes;
        if (denuncia.getConversa() != null) {
            // Ocultar ou remover uma conversa a bloqueia; como foi a moderação que bloqueou, nenhum dos dois desbloqueia.
            ConversaModel conversa = denuncia.getConversa();
            if (decisao != DecisaoModeracao.MANTER) {
                conversa.setBloqueadaPor(moderador);
                String aviso = conversa.isGrupo()
                        ? "O grupo " + conversa.getNome() + " foi bloqueado pela moderação: " + motivo.trim()
                        : "Sua conversa com " + denuncia.getDenunciante().getNome() + " foi bloqueada pela moderação: " + motivo.trim();
                responsaveis(conversa, denuncia.getDenunciante()).forEach(usuario -> notificacaoService.notificar(usuario, aviso, "/mensagens"));
            }
            pendentes = denunciaRepository.findByConversa_IdAndResolvidaEmIsNull(conversa.getId());
        } else if (denuncia.getPost() != null) {
            if (decisao != DecisaoModeracao.MANTER) {
                denuncia.getPost().setStatus(novoStatus);
                denuncia.getPost().setMotivoModeracao(motivo.trim());
                notificacaoService.notificar(denuncia.getPost().getAutor(),
                        "Sua publicação foi " + (decisao == DecisaoModeracao.OCULTAR ? "ocultada" : "removida") + " pela moderação: " + motivo.trim(),
                        "/comunidade");
            }
            pendentes = denunciaRepository.findByPost_IdAndResolvidaEmIsNull(denuncia.getPost().getId());
        } else {
            if (decisao != DecisaoModeracao.MANTER) denuncia.getComentario().setStatus(novoStatus);
            pendentes = denunciaRepository.findByComentario_IdAndResolvidaEmIsNull(denuncia.getComentario().getId());
        }
        LocalDateTime agora = LocalDateTime.now();
        for (DenunciaModel pendente : pendentes) {
            pendente.setDecisao(decisao);
            pendente.setResolvidaPor(moderador);
            pendente.setResolvidaEm(agora);
        }
        log.info("Moderação: {} decidiu {} na denúncia {}", email, decisao, denunciaId);
    }

    /** Mensagens de uma conversa denunciada; o moderador só lê conversas com denúncia pendente. */
    @Transactional(readOnly = true)
    public List<ComunidadeDTO.MensagemDenunciada> mensagensDenunciadas(Long denunciaId) {
        ConversaModel conversa = conversaDenunciada(denunciaId);
        return mensagemRepository.findTop100ByConversa_IdOrderByIdDesc(conversa.getId()).reversed().stream()
                .map(mensagem -> new ComunidadeDTO.MensagemDenunciada(mensagem.getId(), mensagem.getAutor().getNome(),
                        mensagem.getTexto(), mensagem.getFoto(), mensagem.getCriadaEm()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ArquivoModel midiaDenunciada(Long denunciaId, String arquivo) {
        ConversaModel conversa = conversaDenunciada(denunciaId);
        MensagemModel mensagem = mensagemRepository.findByFoto(arquivo)
                .filter(item -> item.getConversa().getId().equals(conversa.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Arquivo não encontrado."));
        return arquivoService.ler("chat/" + mensagem.getFoto()).orElseThrow(() -> new ResourceNotFoundException("Arquivo não encontrado."));
    }

    private ConversaModel conversaDenunciada(Long denunciaId) {
        return denunciaRepository.findById(denunciaId)
                .filter(denuncia -> denuncia.getResolvidaEm() == null && denuncia.getConversa() != null)
                .map(DenunciaModel::getConversa)
                .orElseThrow(() -> new ResourceNotFoundException("Denúncia de conversa não encontrada ou já resolvida."));
    }

    /** Quem responde pela conversa denunciada: a outra pessoa da direta, ou os administradores do grupo. */
    private List<Users> responsaveis(ConversaModel conversa, Users denunciante) {
        return membroRepository.findByConversa_IdOrderByEntrouEmAsc(conversa.getId()).stream()
                .filter(membro -> conversa.isGrupo() ? membro.isAdmin() : !membro.getUsuario().getId().equals(denunciante.getId()))
                .map(MembroModel::getUsuario)
                .toList();
    }

    /** Pessoas pelo nome, para adicionar a um grupo ou abrir conversa; pede ao menos 2 letras. */
    @Transactional(readOnly = true)
    public List<ComunidadeDTO.Autor> buscarPerfis(String termo) {
        String limpo = termo == null ? "" : termo.trim();
        if (limpo.length() < 2) return List.of();
        return userRepository.buscarMembros(limpo, PageRequest.of(0, 10)).stream().map(ComunidadeDTO.Autor::de).toList();
    }

    /** Fotos das publicações marcadas com o pet, da mais nova para a mais antiga; segue a opção "mostrar meus pets". */
    @Transactional(readOnly = true)
    public List<String> fotosDoPet(String email, Long petId) {
        Users eu = usuario(email);
        petRepository.findById(petId).map(pet -> pet.getTutor())
                .filter(tutor -> tutor.getId().equals(eu.getId()) || !Boolean.FALSE.equals(tutor.getMostrarPets()))
                .orElseThrow(() -> new ResourceNotFoundException("Pet não encontrado."));
        return postRepository.findTop60ByPet_IdAndStatusOrderByCriadoEmDesc(petId, ConteudoStatus.PUBLICADO).stream()
                .flatMap(post -> post.getFotos().stream())
                .toList();
    }

    public ArquivoModel midia(String arquivo) {
        if (!ARQUIVO.matcher(arquivo).matches()) throw new ResourceNotFoundException("Arquivo não encontrado.");
        return arquivoService.ler(PASTA + "/" + arquivo).orElseThrow(() -> new ResourceNotFoundException("Arquivo não encontrado."));
    }

    private Users usuario(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    private static boolean admin(Users user) {
        return user.getRoles().stream().anyMatch(role -> "ROLE_ADMIN".equals(role.getNome()));
    }

    private static void exigirAutorOuAdmin(Users eu, Users autor) {
        if (!autor.getId().equals(eu.getId()) && !admin(eu)) {
            throw new ForbiddenException("Você não pode excluir o conteúdo de outra pessoa.");
        }
    }

    private PostModel postPublicado(Long id) {
        return postRepository.findById(id)
                .filter(post -> post.getStatus() == ConteudoStatus.PUBLICADO)
                .orElseThrow(() -> new ResourceNotFoundException("Publicação não encontrada."));
    }

    /** Publicada para todos; oculta só para o próprio autor e para a administração. */
    private void postVisivel(Long id, Users eu) {
        postRepository.findById(id)
                .filter(post -> post.getStatus() == ConteudoStatus.PUBLICADO
                        || (post.getStatus() == ConteudoStatus.OCULTO && (post.getAutor().getId().equals(eu.getId()) || admin(eu))))
                .orElseThrow(() -> new ResourceNotFoundException("Publicação não encontrada."));
    }

    private ComunidadeDTO.Post paraDTO(PostModel post, Users eu, Map<ReacaoTipo, Long> reacoes, ReacaoTipo minha, long comentarios, boolean salvo) {
        boolean meu = post.getAutor().getId().equals(eu.getId());
        return new ComunidadeDTO.Post(post.getId(), post.getTexto(), post.getTipo(), post.getStatus(),
                meu ? post.getMotivoModeracao() : null, post.getCriadoEm(), ComunidadeDTO.Autor.de(post.getAutor()),
                ComunidadeDTO.Pet.de(post.getPet()), new ArrayList<>(post.getFotos()), reacoes, minha, comentarios, meu,
                salvo, post.getEditadoEm());
    }

    private ComunidadeDTO.Comentario paraDTO(ComentarioModel comentario, Users eu) {
        return new ComunidadeDTO.Comentario(comentario.getId(), comentario.getTexto(), comentario.getCriadoEm(),
                ComunidadeDTO.Autor.de(comentario.getAutor()), comentario.getAutor().getId().equals(eu.getId()));
    }
}
