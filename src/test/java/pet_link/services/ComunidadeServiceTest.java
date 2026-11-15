package pet_link.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.dtos.ComunidadeDTO;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.DecisaoModeracao;
import pet_link.enums.PostTipo;
import pet_link.enums.ReacaoTipo;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.models.DenunciaModel;
import pet_link.models.PetModel;
import pet_link.models.PostModel;
import pet_link.models.ReacaoModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.ComentarioRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.ReacaoRepository;
import pet_link.repositories.UserRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComunidadeServiceTest {

    @Mock
    private PostRepository postRepository;
    @Mock
    private ComentarioRepository comentarioRepository;
    @Mock
    private ReacaoRepository reacaoRepository;
    @Mock
    private DenunciaRepository denunciaRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PetRepository petRepository;

    @Mock
    private ArquivoService arquivoService;
    @Mock
    private pet_link.repositories.SalvoRepository salvoRepository;
    @Mock
    private pet_link.repositories.SeguidorRepository seguidorRepository;

    @Mock
    private NotificacaoService notificacaoService;
    @Mock
    private pet_link.repositories.ConversaRepository conversaRepository;
    @Mock
    private pet_link.repositories.MensagemRepository mensagemRepository;
    @Mock
    private pet_link.repositories.MembroRepository membroRepository;

    @InjectMocks
    private ComunidadeService service;

    private Users autor;
    private Users outro;
    private Users admin;
    private PostModel post;

    @BeforeEach
    void setUp() {
        autor = usuario(1L, "autor@email.com", "ROLE_TUTOR");
        outro = usuario(2L, "outro@email.com", "ROLE_TUTOR");
        admin = usuario(3L, "admin@email.com", "ROLE_ADMIN");
        post = new PostModel();
        post.setId(10L);
        post.setAutor(autor);
        post.setTexto("Primeiro passeio sem puxar a guia");
        post.setTipo(PostTipo.CONQUISTA);
    }

    private Users usuario(Long id, String email, String role) {
        Users user = Users.builder().id(id).nome(email).email(email).roles(Set.of(new RolesEntity(role))).build();
        org.mockito.Mockito.lenient().when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void criar_comPetDeOutroTutor_lancaForbidden() {
        when(petRepository.findByIdAndTutor_Id(99L, autor.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.criar(autor.getEmail(), "Olha o Rex", PostTipo.RELATO, 99L, null))
                .isInstanceOf(ForbiddenException.class);
        verify(postRepository, never()).save(any());
    }

    @Test
    void excluirPost_porOutroMembro_lancaForbidden_masAdminPode() {
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));

        assertThatThrownBy(() -> service.excluirPost(outro.getEmail(), 10L)).isInstanceOf(ForbiddenException.class);
        assertThat(post.getStatus()).isEqualTo(ConteudoStatus.PUBLICADO);

        service.excluirPost(admin.getEmail(), 10L);
        assertThat(post.getStatus()).isEqualTo(ConteudoStatus.REMOVIDO);
    }

    @Test
    void reagir_deNovo_trocaOTipoEmVezDeDuplicar() {
        ReacaoModel existente = new ReacaoModel();
        existente.setPost(post);
        existente.setUsuario(outro);
        existente.setTipo(ReacaoTipo.GOSTEI);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(reacaoRepository.findByPost_IdAndUsuario_Id(10L, outro.getId())).thenReturn(Optional.of(existente));

        service.reagir(outro.getEmail(), 10L, ReacaoTipo.PARABENS);

        assertThat(existente.getTipo()).isEqualTo(ReacaoTipo.PARABENS);
        verify(reacaoRepository).save(existente);
    }

    @Test
    void decidir_ocultar_escondeOPostGuardaOMotivoEEncerraAsDenuncias() {
        DenunciaModel denuncia = new DenunciaModel();
        denuncia.setPost(post);
        DenunciaModel outraDenuncia = new DenunciaModel();
        outraDenuncia.setPost(post);
        when(denunciaRepository.findById(5L)).thenReturn(Optional.of(denuncia));
        when(denunciaRepository.findByPost_IdAndResolvidaEmIsNull(10L)).thenReturn(List.of(denuncia, outraDenuncia));

        service.decidir(admin.getEmail(), 5L, DecisaoModeracao.OCULTAR, "Propaganda");

        assertThat(post.getStatus()).isEqualTo(ConteudoStatus.OCULTO);
        assertThat(post.getMotivoModeracao()).isEqualTo("Propaganda");
        assertThat(List.of(denuncia, outraDenuncia)).allSatisfy(item -> {
            assertThat(item.getResolvidaEm()).isNotNull();
            assertThat(item.getDecisao()).isEqualTo(DecisaoModeracao.OCULTAR);
            assertThat(item.getResolvidaPor()).isEqualTo(admin);
        });
    }

    @Test
    void decidir_ocultarSemMotivo_lancaBadRequest_eManterNaoMexeNoPost() {
        DenunciaModel denuncia = new DenunciaModel();
        denuncia.setPost(post);
        when(denunciaRepository.findById(5L)).thenReturn(Optional.of(denuncia));
        when(denunciaRepository.findByPost_IdAndResolvidaEmIsNull(10L)).thenReturn(List.of(denuncia));

        assertThatThrownBy(() -> service.decidir(admin.getEmail(), 5L, DecisaoModeracao.OCULTAR, " "))
                .isInstanceOf(BadRequestException.class);

        service.decidir(admin.getEmail(), 5L, DecisaoModeracao.MANTER, null);
        assertThat(post.getStatus()).isEqualTo(ConteudoStatus.PUBLICADO);
        assertThat(denuncia.getResolvidaEm()).isNotNull();
    }

    @Test
    void conversaDenunciada_soParticipanteDenuncia_eRemoverBloqueiaParaOsDois() {
        pet_link.models.ConversaModel conversa = new pet_link.models.ConversaModel();
        conversa.setId(20L);
        conversa.setTipo(pet_link.enums.ConversaTipo.DIRETA);
        when(conversaRepository.findById(20L)).thenReturn(Optional.of(conversa));
        pet_link.models.MembroModel doAutor = membro(conversa, autor);
        pet_link.models.MembroModel doOutro = membro(conversa, outro);
        lenient().when(membroRepository.findByConversa_IdAndUsuario_Id(20L, autor.getId())).thenReturn(Optional.of(doAutor));
        when(membroRepository.findByConversa_IdOrderByEntrouEmAsc(20L)).thenReturn(List.of(doAutor, doOutro));

        assertThatThrownBy(() -> service.denunciar(admin.getEmail(), new ComunidadeDTO.NovaDenuncia(null, null, 20L, "spam")))
                .isInstanceOf(pet_link.exceptions.ResourceNotFoundException.class);
        service.denunciar(autor.getEmail(), new ComunidadeDTO.NovaDenuncia(null, null, 20L, "ofensa"));
        verify(denunciaRepository).save(org.mockito.ArgumentMatchers.argThat(item -> item.getConversa() == conversa));

        DenunciaModel denuncia = new DenunciaModel();
        denuncia.setConversa(conversa);
        denuncia.setDenunciante(autor);
        when(denunciaRepository.findById(5L)).thenReturn(Optional.of(denuncia));
        when(denunciaRepository.findByConversa_IdAndResolvidaEmIsNull(20L)).thenReturn(List.of(denuncia));

        service.decidir(admin.getEmail(), 5L, DecisaoModeracao.REMOVER, "Ofensa");

        assertThat(conversa.getBloqueadaPor()).isEqualTo(admin);
        verify(notificacaoService).notificar(org.mockito.ArgumentMatchers.eq(outro), any(), any());
        // Resolvida, a conversa volta a ser privada.
        assertThatThrownBy(() -> service.mensagensDenunciadas(5L)).isInstanceOf(pet_link.exceptions.ResourceNotFoundException.class);
    }

    @Test
    void perfil_escondeOsPetsDeQuemPediu_masODonoContinuaVendo() {
        autor.setMostrarPets(false);
        PetModel rex = new PetModel();
        rex.setId(7L);
        rex.setNome("Rex");
        rex.setEspecie("Cachorro");
        when(userRepository.findById(autor.getId())).thenReturn(Optional.of(autor));
        when(petRepository.findByTutor_Id(autor.getId())).thenReturn(List.of(rex));

        ComunidadeDTO.Perfil vistoPorOutro = service.perfil(outro.getEmail(), autor.getId());
        assertThat(vistoPorOutro.pets()).isEmpty();
        assertThat(vistoPorOutro.meu()).isFalse();

        ComunidadeDTO.Perfil vistoPeloDono = service.perfil(autor.getEmail(), null);
        assertThat(vistoPeloDono.pets()).extracting(ComunidadeDTO.Pet::nome).containsExactly("Rex");
        assertThat(vistoPeloDono.meu()).isTrue();
    }

    @Test
    void denunciar_semAlvoOuComDoisAlvos_lancaBadRequest() {
        assertThatThrownBy(() -> service.denunciar(outro.getEmail(), new ComunidadeDTO.NovaDenuncia(null, null, null, "spam")))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.denunciar(outro.getEmail(), new ComunidadeDTO.NovaDenuncia(1L, 2L, null, "spam")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void comentar_avisaOAutorDaPublicacao_masNaoQuandoEleMesmoComenta() {
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(comentarioRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.comentar(outro.getEmail(), 10L, "Que legal!");
        verify(notificacaoService).notificar(org.mockito.ArgumentMatchers.eq(autor), org.mockito.ArgumentMatchers.contains("comentou"), org.mockito.ArgumentMatchers.eq("/comunidade"));

        service.comentar(autor.getEmail(), 10L, "Obrigada!");
        verify(notificacaoService, org.mockito.Mockito.times(1)).notificar(any(), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void editar_soPeloAutor_eRegistraQueFoiEditada() {
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        var dto = new ComunidadeDTO.EditarPost("  Texto corrigido  ", PostTipo.DUVIDA);

        assertThatThrownBy(() -> service.editar(outro.getEmail(), 10L, dto)).isInstanceOf(ForbiddenException.class);
        assertThat(post.getEditadoEm()).isNull();

        ComunidadeDTO.Post editado = service.editar(autor.getEmail(), 10L, dto);
        assertThat(editado.texto()).isEqualTo("Texto corrigido");
        assertThat(editado.tipo()).isEqualTo(PostTipo.DUVIDA);
        assertThat(editado.editadoEm()).isNotNull();
    }

    @Test
    void seguir_naoPermiteSeguirASiMesmo_eNaoDuplica() {
        assertThatThrownBy(() -> service.seguir(autor.getEmail(), autor.getId(), true)).isInstanceOf(BadRequestException.class);

        when(seguidorRepository.findBySeguidor_IdAndSeguido_Id(outro.getId(), autor.getId())).thenReturn(Optional.of(new pet_link.models.SeguidorModel()));
        service.seguir(outro.getEmail(), autor.getId(), true);
        verify(seguidorRepository, never()).save(any());
    }

    @Test
    void salvar_soPublicacaoNoAr_eTirarDosSalvosApaga() {
        when(salvoRepository.findByPost_IdAndUsuario_Id(10L, outro.getId())).thenReturn(Optional.empty());
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        service.salvar(outro.getEmail(), 10L, true);
        verify(salvoRepository).save(any());

        post.setStatus(ConteudoStatus.OCULTO);
        assertThatThrownBy(() -> service.salvar(outro.getEmail(), 10L, true)).isInstanceOf(pet_link.exceptions.ResourceNotFoundException.class);

        var salvo = new pet_link.models.SalvoModel();
        when(salvoRepository.findByPost_IdAndUsuario_Id(10L, outro.getId())).thenReturn(Optional.of(salvo));
        service.salvar(outro.getEmail(), 10L, false);
        verify(salvoRepository).delete(salvo);
    }

    private static pet_link.models.MembroModel membro(pet_link.models.ConversaModel conversa, Users usuario) {
        pet_link.models.MembroModel membro = new pet_link.models.MembroModel();
        membro.setConversa(conversa);
        membro.setUsuario(usuario);
        return membro;
    }
}
