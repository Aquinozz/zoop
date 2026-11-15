package pet_link.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.dtos.ChatDTO;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.enums.ConversaTipo;
import pet_link.models.ConversaModel;
import pet_link.models.MembroModel;
import pet_link.models.MensagemModel;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.ConversaRepository;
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
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ConversaRepository conversaRepository;
    @Mock
    private MensagemRepository mensagemRepository;
    @Mock
    private MembroRepository membroRepository;
    @Mock
    private UserRepository userRepository;

    @Mock
    private ArquivoService arquivoService;
    @Mock
    private pet_link.repositories.AppointmentRepository appointmentRepository;

    @InjectMocks
    private ChatService service;

    private Users tutor;
    private Users outroTutor;
    private Users prestador;
    private ConversaModel conversa;
    private MembroModel doTutor;
    private MembroModel doPrestador;

    @BeforeEach
    void setUp() {
        tutor = usuario(1L, "tutor@email.com", "ROLE_TUTOR");
        outroTutor = usuario(2L, "outro@email.com", "ROLE_TUTOR");
        prestador = usuario(3L, "vet@email.com", "ROLE_PROFISSIONAL");
        PrestadorModel perfil = new PrestadorModel();
        perfil.setNome("Clínica Pet Feliz");
        perfil.setType(pet_link.enums.PrestadorType.values()[0]);
        prestador.setPrestador(perfil);

        LocalDateTime antes = LocalDateTime.now().minusHours(1);
        conversa = new ConversaModel();
        conversa.setId(10L);
        conversa.setTipo(ConversaTipo.DIRETA);
        conversa.setChave("1-3");
        conversa.setCriadaEm(antes);
        conversa.setAtualizadaEm(antes);
        doTutor = membro(conversa, tutor, antes);
        doPrestador = membro(conversa, prestador, antes);
        lenient().when(conversaRepository.existsById(anyLong())).thenReturn(false);
        lenient().when(conversaRepository.existsById(10L)).thenReturn(true);
        lenient().when(conversaRepository.findById(10L)).thenReturn(Optional.of(conversa));
        lenient().when(conversaRepository.findByChave("1-3")).thenReturn(Optional.of(conversa));
        lenient().when(membroRepository.findByConversa_IdAndUsuario_Id(10L, 1L)).thenReturn(Optional.of(doTutor));
        lenient().when(membroRepository.findByConversa_IdAndUsuario_Id(10L, 3L)).thenReturn(Optional.of(doPrestador));
        lenient().when(membroRepository.findByConversa_IdInAndUsuario_IdNot(anyCollection(), eq(1L))).thenReturn(List.of(doPrestador));
        lenient().when(membroRepository.findByConversa_IdInAndUsuario_IdNot(anyCollection(), eq(3L))).thenReturn(List.of(doTutor));
    }

    private Users usuario(Long id, String email, String role) {
        Users user = Users.builder().id(id).nome(email).email(email).roles(Set.of(new RolesEntity(role))).build();
        lenient().when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        lenient().when(userRepository.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    private static MembroModel membro(ConversaModel conversa, Users usuario, LocalDateTime leuEm) {
        MembroModel membro = new MembroModel();
        membro.setConversa(conversa);
        membro.setUsuario(usuario);
        membro.setLeuEm(leuEm);
        membro.setEntrouEm(leuEm);
        return membro;
    }

    @Test
    void profissional_soIniciaConversaComQuemTemAgendamentoComEle() {
        when(appointmentRepository.existsByTutor_IdAndPrestador_Id(outroTutor.getId(), prestador.getId())).thenReturn(false);
        assertThatThrownBy(() -> service.iniciar(prestador.getEmail(), outroTutor.getId())).isInstanceOf(ForbiddenException.class);
        verify(conversaRepository, never()).save(any());

        assertThat(service.iniciar(prestador.getEmail(), tutor.getId()).com().nome()).isEqualTo(tutor.getNome());
    }

    @Test
    void entreTutores_aConversaDiretaELivre_eCriaOsDoisMembros() {
        when(conversaRepository.save(any(ConversaModel.class))).thenAnswer(inv -> {
            ConversaModel nova = inv.getArgument(0);
            nova.setId(11L);
            return nova;
        });
        when(conversaRepository.existsById(11L)).thenReturn(true);
        List<MembroModel> salvos = new java.util.ArrayList<>();
        when(membroRepository.save(any(MembroModel.class))).thenAnswer(inv -> {
            salvos.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(membroRepository.findByConversa_IdAndUsuario_Id(11L, 1L)).thenAnswer(inv -> Optional.of(salvos.getFirst()));

        ChatDTO.Conversa nova = service.iniciar(tutor.getEmail(), outroTutor.getId());

        assertThat(nova.tipo()).isEqualTo(ConversaTipo.DIRETA);
        assertThat(salvos).extracting(MembroModel::getUsuario).containsExactly(tutor, outroTutor);
        assertThat(salvos.getFirst().getConversa().getChave()).isEqualTo("1-2");
    }

    @Test
    void naoAbreConversaConsigoMesmo() {
        assertThatThrownBy(() -> service.iniciar(tutor.getEmail(), tutor.getId())).isInstanceOf(BadRequestException.class);
    }

    @Test
    void conversaBloqueada_naoAceitaMensagens_eSoQuemBloqueouDesbloqueia() {
        assertThat(service.definirBloqueio(prestador.getEmail(), 10L, true).bloqueadaPorMim()).isTrue();

        assertThatThrownBy(() -> service.enviar(tutor.getEmail(), 10L, "oi", null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.enviar(prestador.getEmail(), 10L, "oi", null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.definirBloqueio(tutor.getEmail(), 10L, false)).isInstanceOf(ForbiddenException.class);
        assertThat(conversa.getBloqueadaPor()).isEqualTo(prestador);

        assertThat(service.definirBloqueio(prestador.getEmail(), 10L, false).bloqueada()).isFalse();
        verify(mensagemRepository, never()).save(any());
    }

    @Test
    void iniciar_deNovo_devolveAConversaQueJaExiste() {
        ChatDTO.Conversa resultado = service.iniciar(tutor.getEmail(), prestador.getId());

        assertThat(resultado.id()).isEqualTo(10L);
        assertThat(resultado.com().nome()).isEqualTo("Clínica Pet Feliz");
        verify(conversaRepository, never()).save(any());
    }

    @Test
    void quemNaoParticipa_naoLeNemEnviaNemBaixaFoto() {
        MensagemModel comFoto = new MensagemModel();
        comFoto.setConversa(conversa);
        String arquivo = "3f2b8c1e-0000-4000-8000-000000000000.jpg";
        when(mensagemRepository.findByFoto(arquivo)).thenReturn(Optional.of(comFoto));

        assertThatThrownBy(() -> service.mensagens(outroTutor.getEmail(), 10L, null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.enviar(outroTutor.getEmail(), 10L, "oi", null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.midia(outroTutor.getEmail(), arquivo)).isInstanceOf(ForbiddenException.class);
        verify(mensagemRepository, never()).save(any());
    }

    @Test
    void enviar_semTextoNemFoto_lancaBadRequest() {
        assertThatThrownBy(() -> service.enviar(tutor.getEmail(), 10L, "   ", null)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void enviar_atualizaAPreviaEMarcaComoLidaSoParaQuemEnviou() {
        LocalDateTime prestadorLeuAntes = doPrestador.getLeuEm();
        LocalDateTime tutorLeuAntes = doTutor.getLeuEm();
        when(mensagemRepository.save(any(MensagemModel.class))).thenAnswer(inv -> inv.getArgument(0));

        ChatDTO.Mensagem enviada = service.enviar(tutor.getEmail(), 10L, " Vocês atendem aos sábados? ", null);

        assertThat(enviada.texto()).isEqualTo("Vocês atendem aos sábados?");
        assertThat(enviada.minha()).isTrue();
        assertThat(conversa.getPrevia()).isEqualTo("Vocês atendem aos sábados?");
        assertThat(doTutor.getLeuEm()).isAfter(tutorLeuAntes);
        assertThat(doPrestador.getLeuEm()).isEqualTo(prestadorLeuAntes);
    }

    @Test
    void enviar_noGrupo_aPreviaLevaONomeDeQuemEscreveu() {
        conversa.setTipo(ConversaTipo.GRUPO);
        conversa.setNome("Mães de goldens");
        when(mensagemRepository.save(any(MensagemModel.class))).thenAnswer(inv -> inv.getArgument(0));

        service.enviar(tutor.getEmail(), 10L, "Bom dia!", null);

        assertThat(conversa.getPrevia()).isEqualTo("tutor@email.com: Bom dia!");
    }

    @Test
    void mensagens_marcaALeituraDeQuemAbriu() {
        LocalDateTime prestadorLeuAntes = doPrestador.getLeuEm();
        when(mensagemRepository.findByConversa_IdAndIdGreaterThanOrderByIdAsc(10L, 5L)).thenReturn(List.of());

        service.mensagens(prestador.getEmail(), 10L, 5L);

        assertThat(doPrestador.getLeuEm()).isAfter(prestadorLeuAntes);
    }

    @Test
    void grupoDeAvisos_membroNaoEnvia() {
        conversa.setTipo(ConversaTipo.GRUPO);
        conversa.setOficial(true);
        assertThatThrownBy(() -> service.enviar(tutor.getEmail(), 10L, "oi", null)).isInstanceOf(ForbiddenException.class);
        verify(mensagemRepository, never()).save(any());
    }

    @Test
    void grupo_naoTemBloqueio() {
        conversa.setTipo(ConversaTipo.GRUPO);
        assertThatThrownBy(() -> service.definirBloqueio(tutor.getEmail(), 10L, true)).isInstanceOf(BadRequestException.class);
    }
}
