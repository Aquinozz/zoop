package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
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
import pet_link.models.ComentarioModel;
import pet_link.models.DenunciaModel;
import pet_link.models.PostModel;
import pet_link.models.ReacaoModel;
import pet_link.models.Users;
import pet_link.repositories.ComentarioRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.ReacaoRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.ImagemUpload;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ComunidadeService {

    private static final int MAX_FOTOS = 4;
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

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    @Transactional(readOnly = true)
    public PaginaDTO<ComunidadeDTO.Post> listar(String email, PostTipo tipo, boolean meus, Long autorId, int page, int size) {
        Users eu = usuario(email);
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGINA), Sort.by(Sort.Direction.DESC, "criadoEm"));
        Page<PostModel> posts = meus ? postRepository.findDoAutor(eu.getId(), pageable)
                : autorId != null ? postRepository.findByAutor_IdAndStatus(autorId, ConteudoStatus.PUBLICADO, pageable)
                : tipo != null ? postRepository.findByStatusAndTipo(ConteudoStatus.PUBLICADO, tipo, pageable)
                : postRepository.findByStatus(ConteudoStatus.PUBLICADO, pageable);

        List<Long> ids = posts.getContent().stream().map(PostModel::getId).toList();
        Map<Long, Long> comentarios = new HashMap<>();
        Map<Long, Map<ReacaoTipo, Long>> reacoes = new HashMap<>();
        Map<Long, ReacaoTipo> minhas = new HashMap<>();
        if (!ids.isEmpty()) {
            comentarioRepository.contarPorPost(ids).forEach(linha -> comentarios.put((Long) linha[0], (Long) linha[1]));
            for (ReacaoModel reacao : reacaoRepository.findByPost_IdIn(ids)) {
                Long postId = reacao.getPost().getId();
                reacoes.computeIfAbsent(postId, id -> new EnumMap<>(ReacaoTipo.class)).merge(reacao.getTipo(), 1L, Long::sum);
                if (reacao.getUsuario().getId().equals(eu.getId())) minhas.put(postId, reacao.getTipo());
            }
        }
        return PaginaDTO.de(posts, post -> paraDTO(post, eu, reacoes.getOrDefault(post.getId(), Map.of()),
                minhas.get(post.getId()), comentarios.getOrDefault(post.getId(), 0L)));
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
                pets, mostrarPets, meu);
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
        try {
            Files.createDirectories(pastaDeMidia());
            for (int i = 0; i < arquivos.size(); i++) {
                String nome = UUID.randomUUID() + extensoes.get(i);
                Files.copy(arquivos.get(i).getInputStream(), pastaDeMidia().resolve(nome));
                post.getFotos().add(nome);
            }
        } catch (IOException e) {
            log.error("Erro ao salvar fotos da publicação de {}: {}", email, e.getMessage(), e);
            throw new RuntimeException("Não foi possível salvar as fotos.");
        }

        return paraDTO(postRepository.save(post), eu, Map.of(), null, 0);
    }

    @Transactional
    public void excluirPost(String email, Long id) {
        Users eu = usuario(email);
        PostModel post = postRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Publicação não encontrada."));
        exigirAutorOuAdmin(eu, post.getAutor());
        post.setStatus(ConteudoStatus.REMOVIDO);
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
        return paraDTO(comentarioRepository.save(comentario), eu);
    }

    @Transactional
    public void excluirComentario(String email, Long id) {
        Users eu = usuario(email);
        ComentarioModel comentario = comentarioRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Comentário não encontrado."));
        exigirAutorOuAdmin(eu, comentario.getAutor());
        comentario.setStatus(ConteudoStatus.REMOVIDO);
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
        if ((dto.postId() == null) == (dto.comentarioId() == null)) {
            throw new BadRequestException("Informe a publicação ou o comentário denunciado.");
        }
        DenunciaModel denuncia = new DenunciaModel();
        if (dto.postId() != null) {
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
    }

    @Transactional(readOnly = true)
    public List<ComunidadeDTO.Denuncia> filaDeModeracao() {
        return denunciaRepository.findByResolvidaEmIsNullOrderByCriadaEmAsc().stream().map(denuncia -> {
            PostModel post = denuncia.getPost();
            ComentarioModel comentario = denuncia.getComentario();
            return new ComunidadeDTO.Denuncia(denuncia.getId(), denuncia.getMotivo(), denuncia.getCriadaEm(),
                    denuncia.getDenunciante().getNome(),
                    post != null ? post.getId() : comentario.getPost().getId(),
                    comentario != null ? comentario.getId() : null,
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
        if (denuncia.getPost() != null) {
            if (decisao != DecisaoModeracao.MANTER) {
                denuncia.getPost().setStatus(novoStatus);
                denuncia.getPost().setMotivoModeracao(motivo.trim());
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

    public Resource midia(String arquivo) {
        if (!ARQUIVO.matcher(arquivo).matches()) throw new ResourceNotFoundException("Arquivo não encontrado.");
        Resource resource = new FileSystemResource(pastaDeMidia().resolve(arquivo));
        if (!resource.exists()) throw new ResourceNotFoundException("Arquivo não encontrado.");
        return resource;
    }

    private Path pastaDeMidia() {
        return Paths.get(uploadDir).resolve("comunidade");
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

    private ComunidadeDTO.Post paraDTO(PostModel post, Users eu, Map<ReacaoTipo, Long> reacoes, ReacaoTipo minha, long comentarios) {
        boolean meu = post.getAutor().getId().equals(eu.getId());
        return new ComunidadeDTO.Post(post.getId(), post.getTexto(), post.getTipo(), post.getStatus(),
                meu ? post.getMotivoModeracao() : null, post.getCriadoEm(), ComunidadeDTO.Autor.de(post.getAutor()),
                ComunidadeDTO.Pet.de(post.getPet()), new ArrayList<>(post.getFotos()), reacoes, minha, comentarios, meu);
    }

    private ComunidadeDTO.Comentario paraDTO(ComentarioModel comentario, Users eu) {
        return new ComunidadeDTO.Comentario(comentario.getId(), comentario.getTexto(), comentario.getCriadoEm(),
                ComunidadeDTO.Autor.de(comentario.getAutor()), comentario.getAutor().getId().equals(eu.getId()));
    }
}
