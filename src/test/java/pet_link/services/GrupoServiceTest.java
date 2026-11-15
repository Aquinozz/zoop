package pet_link.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.enums.ConversaTipo;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.models.ConversaModel;
import pet_link.models.MembroModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.ConversaRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.MembroRepository;
import pet_link.repositories.MensagemRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GrupoServiceTest {

    @Mock
    private ChatService chatService;
    @Mock
    private ConversaRepository conversaRepository;
    @Mock
    private MembroRepository membroRepository;
    @Mock
    private MensagemRepository mensagemRepository;
    @Mock
    private DenunciaRepository denunciaRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ArquivoService arquivoService;
    @Mock
    private NotificacaoService notificacaoService;

    @InjectMocks
    private GrupoService service;

    private Users ana;
    private Users bia;
    private ConversaModel grupo;
    private MembroModel daAna;
    private MembroModel daBia;

    @BeforeEach
    void setUp() {
        ana = usuario(1L, "ana@email.com");
        bia = usuario(2L, "bia@email.com");
        grupo = new ConversaModel();
        grupo.setId(30L);
        grupo.setTipo(ConversaTipo.GRUPO);
        grupo.setNome("Mães de goldens");
        lenient().when(conversaRepository.findById(30L)).thenReturn(Optional.of(grupo));
        daAna = membro(ana, true, 1);
        daBia = membro(bia, false, 2);
        lenient().when(chatService.membroDe(30L, ana)).thenReturn(daAna);
        lenient().when(chatService.membroDe(30L, bia)).thenReturn(daBia);
        lenient().when(membroRepository.findByConversa_IdAndUsuario_Id(30L, 1L)).thenReturn(Optional.of(daAna));
        lenient().when(membroRepository.findByConversa_IdAndUsuario_Id(30L, 2L)).thenReturn(Optional.of(daBia));
    }

    private Users usuario(Long id, String email) {
        Users user = Users.builder().id(id).nome(email).email(email).roles(Set.of(new RolesEntity("ROLE_TUTOR"))).build();
        lenient().when(chatService.usuario(email)).thenReturn(user);
        lenient().when(userRepository.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    private MembroModel membro(Users usuario, boolean admin, int horasAtras) {
        MembroModel membro = new MembroModel();
        membro.setConversa(grupo);
        membro.setUsuario(usuario);
        membro.setAdmin(admin);
        membro.setEntrouEm(LocalDateTime.now().minusHours(horasAtras));
        return membro;
    }

    @Test
    void soAdministradorEditaAdicionaRemoveEExclui() {
        assertThatThrownBy(() -> service.adicionar(bia.getEmail(), 30L, 1L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.remover(bia.getEmail(), 30L, 1L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.excluir(bia.getEmail(), 30L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.definirAdmin(bia.getEmail(), 30L, 2L, true)).isInstanceOf(ForbiddenException.class);
        verify(conversaRepository, never()).apagar(any());
    }

    @Test
    void grupoPrivado_naoDeixaEntrarSemSerAdicionado() {
        Users carla = usuario(3L, "carla@email.com");
        grupo.setPublico(false);

        assertThatThrownBy(() -> service.entrar(carla.getEmail(), 30L)).isInstanceOf(ForbiddenException.class);

        grupo.setPublico(true);
        service.entrar(carla.getEmail(), 30L);
        verify(chatService).adicionarMembro(grupo, carla, false);
    }

    @Test
    void ultimoAdministradorSai_oMembroMaisAntigoAssume() {
        when(membroRepository.findByConversa_IdOrderByEntrouEmAsc(30L)).thenReturn(List.of(daBia));

        service.remover(ana.getEmail(), 30L, 1L);

        verify(membroRepository).delete(daAna);
        assertThat(daBia.isAdmin()).isTrue();
    }

    @Test
    void ultimoMembroSai_oGrupoEApagado() {
        when(membroRepository.findByConversa_IdOrderByEntrouEmAsc(30L)).thenReturn(List.of());

        service.remover(ana.getEmail(), 30L, 1L);

        verify(mensagemRepository).apagarDaConversa(30L);
        verify(conversaRepository).apagar(30L);
    }

    @Test
    void naoTiraOUltimoAdministrador() {
        when(membroRepository.existsByConversa_IdAndAdminTrue(30L)).thenReturn(false);

        assertThatThrownBy(() -> service.definirAdmin(ana.getEmail(), 30L, 1L, false)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void grupoDeAvisos_ninguemSaiNemVeOsMembros() {
        grupo.setOficial(true);

        assertThatThrownBy(() -> service.remover(bia.getEmail(), 30L, 2L)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.membros(bia.getEmail(), 30L)).isInstanceOf(ForbiddenException.class);
        verify(membroRepository, never()).delete(any());
    }

    @Test
    void grupoDeAvisos_contaExcluidaSaiSemPromoverNinguem() {
        grupo.setOficial(true);
        when(membroRepository.findByUsuario_Id(2L)).thenReturn(List.of(daBia));

        service.sairDeTodos(bia);

        verify(membroRepository).delete(daBia);
        verify(conversaRepository, never()).apagar(any());
        assertThat(daAna.isAdmin()).isTrue();
    }

    @Test
    void garantirNosAvisos_incluiQuemFaltaEDeixaAEquipeDeFora() {
        grupo.setOficial(true);
        when(conversaRepository.findFirstByOficialTrue()).thenReturn(Optional.of(grupo));
        Users carla = usuario(3L, "carla@email.com");
        Users equipe = Users.builder().id(9L).nome("Admin").email("admin@zoop").roles(Set.of(new RolesEntity("ROLE_ADMIN"))).build();

        service.garantirNosAvisos(carla);
        service.garantirNosAvisos(ana);
        service.garantirNosAvisos(equipe);

        verify(chatService).adicionarMembro(grupo, carla, false);
        verify(chatService, never()).adicionarMembro(grupo, ana, false);
        verify(chatService, never()).adicionarMembro(grupo, equipe, false);
    }

    @Test
    void publicarAviso_atualizaAPreviaComoEquipe() {
        grupo.setOficial(true);
        when(conversaRepository.findFirstByOficialTrue()).thenReturn(Optional.of(grupo));
        Users equipe = usuario(9L, "admin@zoop");

        service.publicarAviso(equipe.getEmail(), "  Novidade: agora tem grupos!  ");

        assertThat(grupo.getPrevia()).isEqualTo("Equipe Zoop: Novidade: agora tem grupos!");
        verify(mensagemRepository).save(org.mockito.ArgumentMatchers.argThat(mensagem -> "Novidade: agora tem grupos!".equals(mensagem.getTexto())));
    }

    @Test
    void adicionar_avisaQuemFoiAdicionado() {
        Users carla = usuario(3L, "carla@email.com");

        service.adicionar(ana.getEmail(), 30L, 3L);

        verify(chatService).adicionarMembro(grupo, carla, false);
        verify(notificacaoService).notificar(org.mockito.ArgumentMatchers.eq(carla), org.mockito.ArgumentMatchers.contains("Mães de goldens"), any());
    }
}
