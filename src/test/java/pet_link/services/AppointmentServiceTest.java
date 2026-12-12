package pet_link.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.dtos.AppointmentRequestDTO;
import pet_link.dtos.AppointmentResponseDTO;
import pet_link.dtos.PropostaHorarioDTO;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.NotificacaoTipo;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.models.AppointmentModel;
import pet_link.models.HorarioServico;
import pet_link.models.PetModel;
import pet_link.models.PrecoServico;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.Intervalo;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock
    private AppointmentRepository repository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PetRepository petRepository;

    @Mock
    private NotificacaoService notificacaoService;

    @InjectMocks
    private AppointmentService service;

    private Users tutor;
    private Users prestador;
    private PetModel pet;

    @BeforeEach
    void setUp() {
        tutor = usuario(1L, "ROLE_TUTOR");
        prestador = usuario(2L, "ROLE_PROFISSIONAL");
        PrestadorModel perfil = new PrestadorModel();
        perfil.setId(10L);
        perfil.setUser(prestador);
        prestador.setPrestador(perfil);

        pet = new PetModel();
        pet.setId(5L);
        pet.setTutor(tutor);
    }

    private Users usuario(Long id, String role) {
        return Users.builder()
                .id(id)
                .nome("Usuário " + id)
                .email("user" + id + "@test.com")
                .senha("x")
                .roles(Set.of(new RolesEntity(role)))
                .build();
    }

    private AppointmentModel agendamento(AppointmentStatus status) {
        AppointmentModel app = new AppointmentModel();
        app.setId(1L);
        app.setTutor(tutor);
        app.setPrestador(prestador);
        app.setDataHora(LocalDateTime.now().plusDays(2));
        app.setStatus(status);
        return app;
    }

    private static Intervalo meiaHora(LocalDateTime inicio) {
        return new Intervalo(inicio, inicio.plusMinutes(30));
    }

    private AppointmentRequestDTO dto(Long petId, Long prestadorId, Long tutorId) {
        AppointmentRequestDTO dto = new AppointmentRequestDTO();
        dto.setTutorId(tutorId);
        dto.setPetId(petId);
        dto.setPrestadorId(prestadorId);
        dto.setServico("Consulta");
        dto.setDataHora(LocalDateTime.now().plusDays(2));
        return dto;
    }

    @Test
    void criar_vinculaTutorAutenticado() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.criar(dto(pet.getId(), prestador.getId(), tutor.getId()), tutor.getEmail());

        assertThat(result.getStatus()).isEqualTo("AGENDADO");
        assertThat(result.getTutor()).isNotNull();
        verify(repository).save(any(AppointmentModel.class));
    }

    @Test
    void criar_quandoTutorIdDivergente_lancaForbidden() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));

        assertThatThrownBy(() -> service.criar(dto(pet.getId(), prestador.getId(), 99L), tutor.getEmail()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void criar_quandoPrestadorSemPerfil_lancaBadRequest() {
        Users semPerfil = usuario(3L, "ROLE_PROFISSIONAL");
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(semPerfil.getId())).thenReturn(Optional.of(semPerfil));

        assertThatThrownBy(() -> service.criar(dto(pet.getId(), semPerfil.getId(), tutor.getId()), tutor.getEmail()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void criar_quandoPetDeOutroTutor_lancaForbidden() {
        Users outro = usuario(99L, "ROLE_TUTOR");
        pet.setTutor(outro);

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        assertThatThrownBy(() -> service.criar(dto(pet.getId(), prestador.getId(), tutor.getId()), tutor.getEmail()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void criar_quandoDataPassada_lancaBadRequest() {
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setDataHora(LocalDateTime.now().minusDays(1));

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        assertThatThrownBy(() -> service.criar(dto, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void criar_quandoHorarioOcupado_lancaBadRequest() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.existeConflito(eq(prestador.getId()), any(), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.criar(dto(pet.getId(), prestador.getId(), tutor.getId()), tutor.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ocupado");
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void criar_verificaConflitoNosTrintaMinutosDoAtendimento() {
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        service.criar(dto, tutor.getEmail());

        verify(repository).existeConflito(
                eq(prestador.getId()),
                eq(List.of(AppointmentStatus.AGENDADO, AppointmentStatus.CONFIRMADO)),
                eq(dto.getDataHora()),
                eq(dto.getDataHora().plusMinutes(30)),
                eq(-1L));
    }

    @Test
    void criar_servicoPorHora_usaADuracaoEscolhida() {
        prestador.getPrestador().setServicos("Passeio");
        prestador.getPrestador().setPrecos(List.of(new PrecoServico("Passeio", BigDecimal.valueOf(40), true)));
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setServico("passeio");
        dto.setDuracaoMinutos(120);

        criarComMocks(dto);

        verify(repository).existeConflito(eq(prestador.getId()), any(), eq(dto.getDataHora()), eq(dto.getDataHora().plusMinutes(120)), eq(-1L));
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(salvo -> salvo.getDuracaoMinutos() == 120));
    }

    @Test
    void criar_duracaoSoEmServicoPorHoraEDeMeiaEmMeiaHora() {
        prestador.getPrestador().setServicos("Passeio, Consulta");
        prestador.getPrestador().setPrecos(List.of(new PrecoServico("Passeio", BigDecimal.valueOf(40), true), new PrecoServico("Consulta", BigDecimal.TEN)));
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        for (var pedido : List.of(java.util.Map.entry("Consulta", 60), java.util.Map.entry("Passeio", 45), java.util.Map.entry("Passeio", 510))) {
            AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
            dto.setServico(pedido.getKey());
            dto.setDuracaoMinutos(pedido.getValue());
            assertThatThrownBy(() -> service.criar(dto, tutor.getEmail())).isInstanceOf(BadRequestException.class);
        }
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void criar_comAtendimentoDomiciliar_salvaEndereco() {
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setAtendimentoDomiciliar(true);
        dto.setEnderecoAtendimento("Rua das Flores, 123 - Centro");
        dto.setLatitudeAtendimento(-12.9714);
        dto.setLongitudeAtendimento(-38.5014);

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.criar(dto, tutor.getEmail());

        assertThat(result.getAtendimentoDomiciliar()).isTrue();
        verify(notificacaoService).notificar(eq(prestador), eq(NotificacaoTipo.PEDIDO), contains("pediu um agendamento de Consulta"), eq("/profissional/agenda"));
        assertThat(result.getEnderecoAtendimento()).isEqualTo("Rua das Flores, 123 - Centro");
        assertThat(result.getLatitudeAtendimento()).isEqualTo(-12.9714);
        assertThat(result.getLongitudeAtendimento()).isEqualTo(-38.5014);
    }

    @Test
    void criar_quandoDomiciliarSemEndereco_lancaBadRequest() {
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setAtendimentoDomiciliar(true);

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        assertThatThrownBy(() -> service.criar(dto, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void criar_semDomiciliar_enderecoNulo() {
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setAtendimentoDomiciliar(false);

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.criar(dto, tutor.getEmail());

        assertThat(result.getAtendimentoDomiciliar()).isFalse();
        assertThat(result.getEnderecoAtendimento()).isNull();
    }

    @Test
    void atualizar_propagaEnderecoDomiciliar() {
        AppointmentModel app = agendamento(AppointmentStatus.AGENDADO);
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setAtendimentoDomiciliar(true);
        dto.setEnderecoAtendimento("Av. Brasil, 456");

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizar(app.getId(), dto, tutor.getEmail());

        assertThat(result.getAtendimentoDomiciliar()).isTrue();
        assertThat(result.getEnderecoAtendimento()).isEqualTo("Av. Brasil, 456");
    }

    @Test
    void atualizar_quandoFinalizadoOuCancelado_lancaBadRequest() {
        for (AppointmentStatus status : List.of(AppointmentStatus.FINALIZADO, AppointmentStatus.CANCELADO)) {
            AppointmentModel app = agendamento(status);
            when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
            when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> service.atualizar(app.getId(), dto(pet.getId(), prestador.getId(), tutor.getId()), tutor.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("não podem ser alterados");
        }
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void atualizarStatus_prestadorPodeConfirmar() {
        AppointmentModel app = agendamento(AppointmentStatus.AGENDADO);
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizarStatus(1L, "CONFIRMADO", prestador.getEmail());

        assertThat(result.getStatus()).isEqualTo("CONFIRMADO");
        // Quem agiu foi o profissional, então o aviso vai para o tutor.
        verify(notificacaoService).notificar(eq(tutor), eq(NotificacaoTipo.CONFIRMACAO), contains("confirmou"), eq("/tutor/agendamentos"));
    }

    @Test
    void atualizarStatus_tutorNaoPodeConfirmar_lancaForbidden() {
        AppointmentModel app = agendamento(AppointmentStatus.AGENDADO);
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.atualizarStatus(1L, "CONFIRMADO", tutor.getEmail()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void atualizarStatus_tutorPodeCancelar() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizarStatus(1L, "CANCELADO", tutor.getEmail());

        assertThat(result.getStatus()).isEqualTo("CANCELADO");
        // O tutor cancelou: o aviso vai para o profissional, não para ele mesmo.
        verify(notificacaoService).notificar(eq(prestador), eq(NotificacaoTipo.CANCELAMENTO), contains("cancelou"), eq("/profissional/agenda"));
        verify(notificacaoService, never()).notificar(eq(tutor), any(NotificacaoTipo.class), anyString(), anyString());
    }

    @Test
    void atualizarStatus_finalizarAntesDoHorario_lancaBadRequest() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.atualizarStatus(1L, "FINALIZADO", prestador.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("a partir do horário marcado");
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void atualizarStatus_prestadorPodeFinalizarDepoisDoHorario() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        // Começo de hoje: já passou e é sempre o mesmo dia (uma hora atrás vira ontem quando o teste roda de madrugada).
        app.setDataHora(LocalDate.now().atStartOfDay());
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizarStatus(1L, "FINALIZADO", prestador.getEmail());

        assertThat(result.getStatus()).isEqualTo("FINALIZADO");
        verify(notificacaoService).notificar(eq(tutor), eq(NotificacaoTipo.CONCLUSAO), contains("concluiu"), eq("/tutor/historico"));
    }

    @Test
    void atualizarStatus_prestadorNaoFinalizaDepoisDoDia_lancaBadRequest() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHora(LocalDate.now().minusDays(1).atTime(10, 0));
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.atualizarStatus(1L, "FINALIZADO", prestador.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no dia do atendimento");
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void atualizarStatus_prestadorAindaCancelaDepoisDoDia() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHora(LocalDate.now().minusDays(1).atTime(10, 0));
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizarStatus(1L, "CANCELADO", prestador.getEmail());

        assertThat(result.getStatus()).isEqualTo("CANCELADO");
    }

    @Test
    void atualizarStatus_adminFinalizaDepoisDoDia() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHora(LocalDate.now().minusDays(1).atTime(10, 0));
        Users admin = usuario(1L, "ROLE_ADMIN");
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizarStatus(1L, "FINALIZADO", admin.getEmail());

        assertThat(result.getStatus()).isEqualTo("FINALIZADO");
    }

    @Test
    void atualizarStatus_cancelarLimpaAPropostaDeHorario() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHoraProposta(app.getDataHora().plusHours(2));
        app.setMotivoProposta("Imprevisto");
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizarStatus(1L, "CANCELADO", tutor.getEmail());

        assertThat(result.getDataHoraProposta()).isNull();
        assertThat(result.getMotivoProposta()).isNull();
    }

    @Test
    void proporHorario_prestadorDono_guardaPropostaEAvisaTutor() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        LocalDateTime original = app.getDataHora();
        PropostaHorarioDTO dto = new PropostaHorarioDTO();
        dto.setDataHora(original.plusHours(2));
        dto.setMotivo("  Imprevisto na clínica  ");
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.proporHorario(1L, dto, prestador.getEmail());

        // O horário original continua valendo até o tutor responder.
        assertThat(result.getDataHora()).isEqualTo(original);
        assertThat(result.getStatus()).isEqualTo("CONFIRMADO");
        assertThat(result.getDataHoraProposta()).isEqualTo(dto.getDataHora());
        assertThat(result.getMotivoProposta()).isEqualTo("Imprevisto na clínica");
        verify(repository).existeConflito(eq(prestador.getId()), any(), any(), any(), eq(app.getId()));
        verify(notificacaoService).notificar(eq(tutor), eq(NotificacaoTipo.REMARCACAO), contains("propôs mudar"), eq("/tutor/agendamentos"));
    }

    @Test
    void proporHorario_tutorNaoPode_lancaForbidden() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        PropostaHorarioDTO dto = new PropostaHorarioDTO();
        dto.setDataHora(app.getDataHora().plusHours(2));
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.proporHorario(1L, dto, tutor.getEmail()))
                .isInstanceOf(ForbiddenException.class);
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void proporHorario_horarioOcupadoOuIgualAoAtual_lancaBadRequest() {
        AppointmentModel app = agendamento(AppointmentStatus.AGENDADO);
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        PropostaHorarioDTO mesmo = new PropostaHorarioDTO();
        mesmo.setDataHora(app.getDataHora());
        assertThatThrownBy(() -> service.proporHorario(1L, mesmo, prestador.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("diferente do atual");

        PropostaHorarioDTO ocupado = new PropostaHorarioDTO();
        ocupado.setDataHora(app.getDataHora().plusHours(2));
        when(repository.existeConflito(eq(prestador.getId()), any(), any(), any(), any())).thenReturn(true);
        assertThatThrownBy(() -> service.proporHorario(1L, ocupado, prestador.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ocupado");
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void aceitarProposta_moveParaONovoHorarioEConfirma() {
        AppointmentModel app = agendamento(AppointmentStatus.AGENDADO);
        LocalDateTime proposta = app.getDataHora().plusHours(2);
        app.setDataHoraProposta(proposta);
        app.setMotivoProposta("Imprevisto");
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.aceitarProposta(1L, tutor.getEmail());

        assertThat(result.getDataHora()).isEqualTo(proposta);
        assertThat(result.getStatus()).isEqualTo("CONFIRMADO");
        assertThat(result.getDataHoraProposta()).isNull();
        verify(notificacaoService).notificar(eq(prestador), eq(NotificacaoTipo.CONFIRMACAO), contains("aceitou o novo horário"), eq("/profissional/agenda"));
    }

    @Test
    void aceitarProposta_semProposta_lancaBadRequest() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.aceitarProposta(1L, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class);
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void atualizar_tutorEscolheOutroHorarioDepoisDaProposta_voltaParaOProfissionalAceitar() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHoraProposta(app.getDataHora().plusHours(2));
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setDataHora(app.getDataHora().plusDays(1));

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizar(app.getId(), dto, tutor.getEmail());

        assertThat(result.getDataHora()).isEqualTo(dto.getDataHora());
        assertThat(result.getStatus()).isEqualTo("AGENDADO");
        assertThat(result.getDataHoraProposta()).isNull();
    }

    @Test
    void atualizar_tutorRemarcaAtendimentoConfirmado_voltaParaOProfissionalConfirmar() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setDataHora(app.getDataHora().plusDays(1));

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizar(app.getId(), dto, tutor.getEmail());

        assertThat(result.getDataHora()).isEqualTo(dto.getDataHora());
        assertThat(result.getStatus()).isEqualTo("AGENDADO");
    }

    @Test
    void atualizar_tutorEscolheExatamenteOHorarioProposto_ficaConfirmadoComoNoAceite() {
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHoraProposta(app.getDataHora().plusHours(2));
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setDataHora(app.getDataHoraProposta());

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponseDTO result = service.atualizar(app.getId(), dto, tutor.getEmail());

        assertThat(result.getDataHora()).isEqualTo(dto.getDataHora());
        assertThat(result.getStatus()).isEqualTo("CONFIRMADO");
        assertThat(result.getDataHoraProposta()).isNull();
    }

    @Test
    void horariosOcupados_incluiOsHorariosPropostos() {
        java.time.LocalDate dia = java.time.LocalDate.of(2026, 11, 10);
        // Um passeio de uma hora às 10h ocupa os blocos das 10:00 e das 10:30.
        when(repository.horariosOcupados(eq(prestador.getId()), any(), any(), any())).thenReturn(List.of(new Intervalo(dia.atTime(10, 0), dia.atTime(11, 0))));
        when(repository.horariosPropostos(eq(prestador.getId()), any(), any(), any())).thenReturn(List.of(meiaHora(dia.atTime(9, 0))));

        assertThat(service.horariosOcupados(prestador.getId(), dia)).containsExactly("09:00", "10:00", "10:30");
    }

    @Test
    void horariosConfirmados_buscaSoOsConfirmadosDoDia() {
        java.time.LocalDate dia = java.time.LocalDate.of(2026, 11, 10);
        when(repository.horariosOcupados(prestador.getId(), List.of(AppointmentStatus.CONFIRMADO), dia.atStartOfDay(), dia.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(meiaHora(dia.atTime(9, 0)), meiaHora(dia.atTime(14, 30))));

        assertThat(service.horariosConfirmados(prestador.getId(), dia)).containsExactly("09:00", "14:30");
        verify(repository, never()).horariosPropostos(any(), any(), any(), any());
    }

    @Test
    void atualizarStatus_transicaoInvalida_lancaBadRequest() {
        AppointmentModel app = agendamento(AppointmentStatus.AGENDADO);
        Users admin = usuario(1L, "ROLE_ADMIN");
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.atualizarStatus(1L, "FINALIZADO", admin.getEmail()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void atualizarStatus_mesmoStatus_lancaBadRequest() {
        AppointmentModel app = agendamento(AppointmentStatus.CANCELADO);
        Users admin = usuario(1L, "ROLE_ADMIN");
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.atualizarStatus(1L, "CANCELADO", admin.getEmail()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void criar_travaOProfissionalAntesDeChecarConflito() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        service.criar(dto(pet.getId(), prestador.getId(), tutor.getId()), tutor.getEmail());

        var ordem = org.mockito.Mockito.inOrder(userRepository, repository);
        ordem.verify(userRepository).travarPorId(prestador.getId());
        ordem.verify(repository).existeConflito(eq(prestador.getId()), any(), any(), any(), any());
        ordem.verify(repository).save(any(AppointmentModel.class));
    }

    @Test
    void listarTodos_comPeriodo_filtraNoRepositorioComFimInclusivo() {
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        java.time.LocalDate de = java.time.LocalDate.of(2026, 10, 5);
        java.time.LocalDate ate = java.time.LocalDate.of(2026, 10, 11);

        service.listarTodos(prestador.getEmail(), de, ate);

        verify(repository).findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(
                prestador.getId(), de.atStartOfDay(), ate.plusDays(1).atStartOfDay());
        verify(repository, never()).findByPrestador_Id(prestador.getId());
    }

    @Test
    void listarTodos_tutorUsaRepositorioDoTutor() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByTutor_Id(tutor.getId())).thenReturn(List.of());

        service.listarTodos(tutor.getEmail());

        verify(repository).findByTutor_Id(tutor.getId());
    }

    @Test
    void listarTodos_prestadorUsaRepositorioDoPrestador() {
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findByPrestador_Id(prestador.getId())).thenReturn(List.of());

        service.listarTodos(prestador.getEmail());

        verify(repository).findByPrestador_Id(prestador.getId());
    }

    @Test
    void listarTodos_adminUsaFindAll() {
        Users admin = usuario(1L, "ROLE_ADMIN");
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(repository.findAll()).thenReturn(List.of());

        service.listarTodos(admin.getEmail());

        verify(repository).findAll();
    }

    @Test
    void deletar_quandoNaoDonos_lancaForbidden() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(1L, tutor.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deletar(1L, tutor.getEmail()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void deletar_adminPodeDeletarQualquer() {
        Users admin = usuario(1L, "ROLE_ADMIN");
        AppointmentModel app = agendamento(AppointmentStatus.CANCELADO);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));

        service.deletar(app.getId(), admin.getEmail());

        verify(repository).delete(app);
    }

    @Test
    void deletar_quandoNaoCancelado_lancaBadRequest() {
        AppointmentModel app = agendamento(AppointmentStatus.FINALIZADO);
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(app.getId(), tutor.getId())).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.deletar(app.getId(), tutor.getEmail()))
                .isInstanceOf(BadRequestException.class);
        verify(repository, never()).delete(any(AppointmentModel.class));
    }

    @Test
    void apagarEnderecosDe_limpaOEnderecoDosAgendamentosDoTutor_inclusiveOsPassados() {
        AppointmentModel passado = agendamento(AppointmentStatus.FINALIZADO);
        passado.setAtendimentoDomiciliar(true);
        passado.setEnderecoAtendimento("Rua das Flores, 10");
        passado.setLatitudeAtendimento(-12.9);
        passado.setLongitudeAtendimento(-38.5);
        when(repository.findByTutor_Id(tutor.getId())).thenReturn(List.of(passado));

        service.apagarEnderecosDe(tutor);

        assertThat(passado.getEnderecoAtendimento()).isNull();
        assertThat(passado.getLatitudeAtendimento()).isNull();
        assertThat(passado.getLongitudeAtendimento()).isNull();
    }

    @Test
    void criar_emDataBloqueadaPeloProfissional_lancaBadRequest() {
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        prestador.getPrestador().getDiasBloqueados().add(dto.getDataHora().toLocalDate());

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        assertThatThrownBy(() -> service.criar(dto, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("não atende nesta data");
        verify(repository, never()).save(any());
    }

    @Test
    void criar_comProfissionalSemMensalidadeEmDia_lancaBadRequest() {
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        prestador.getPrestador().setAssinaturaStatus(pet_link.enums.AssinaturaStatus.ATRASADA);

        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        assertThatThrownBy(() -> service.criar(dto, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("não está recebendo agendamentos");
        verify(repository, never()).save(any());
    }

    /** Clínica que atende consulta e banho e tosa ao mesmo tempo (equipes diferentes). */
    private void atendeServicosJuntos() {
        prestador.getPrestador().setServicos("Consulta, Banho e Tosa");
        prestador.getPrestador().setAtendeServicosJuntos(true);
    }

    private void criarComMocks(AppointmentRequestDTO dto) {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));
        service.criar(dto, tutor.getEmail());
    }

    @Test
    void criar_quandoAtendeServicosJuntos_conflitaSoComOMesmoServico() {
        atendeServicosJuntos();
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setServico("  banho e tosa ");

        criarComMocks(dto);

        // Grafia da lista do profissional, para o mesmo serviço não escapar da regra.
        verify(repository).existeConflitoDoServico(eq(prestador.getId()), any(), any(), any(), eq("Banho e Tosa"), eq(-1L));
        verify(repository, never()).existeConflito(any(), any(), any(), any(), any());
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(salvo -> "Banho e Tosa".equals(salvo.getServico())));
    }

    @Test
    void criar_semAtenderServicosJuntos_umAtendimentoOcupaOHorarioInteiro() {
        prestador.getPrestador().setServicos("Consulta, Banho e Tosa");

        criarComMocks(dto(pet.getId(), prestador.getId(), tutor.getId()));

        verify(repository).existeConflito(eq(prestador.getId()), any(), any(), any(), eq(-1L));
        verify(repository, never()).existeConflitoDoServico(any(), any(), any(), any(), any(), any());
    }

    @Test
    void criar_semServicoEscolhido_ocupaOHorarioInteiroMesmoAtendendoJuntos() {
        atendeServicosJuntos();
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setServico(" ");

        criarComMocks(dto);

        verify(repository).existeConflito(eq(prestador.getId()), any(), any(), any(), eq(-1L));
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(salvo -> salvo.getServico() == null));
    }

    @Test
    void criar_servicoQueOProfissionalNaoOferece_lancaBadRequest() {
        atendeServicosJuntos();
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setServico("Cirurgia");
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        assertThatThrownBy(() -> service.criar(dto, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("serviços oferecidos");
        verify(repository, never()).save(any());
    }

    @Test
    void criar_foraDoHorarioProprioDoServico_lancaBadRequest() {
        atendeServicosJuntos();
        prestador.getPrestador().getHorariosPorServico().add(new HorarioServico("Banho e Tosa", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0)));
        AppointmentRequestDTO dto = dto(pet.getId(), prestador.getId(), tutor.getId());
        dto.setServico("Banho e Tosa");
        dto.setDataHora(LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(10, 0));
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));

        assertThatThrownBy(() -> service.criar(dto, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("serviço não é atendido");
        verify(repository, never()).save(any());
    }

    @Test
    void proporHorario_quandoAtendeServicosJuntos_conflitaSoComOMesmoServico() {
        atendeServicosJuntos();
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setServico("Consulta");
        PropostaHorarioDTO dto = new PropostaHorarioDTO();
        dto.setDataHora(app.getDataHora().plusHours(2));
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(app.getId())).thenReturn(Optional.of(app));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        service.proporHorario(1L, dto, prestador.getEmail());

        verify(repository).existeConflitoDoServico(eq(prestador.getId()), any(), any(), any(), eq("Consulta"), eq(app.getId()));
    }

    @Test
    void horariosOcupados_comServico_contaSoOMesmoServicoQuandoAtendeJuntos() {
        atendeServicosJuntos();
        LocalDate dia = LocalDate.of(2026, 11, 10);
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(repository.horariosOcupadosDoServico(eq(prestador.getId()), any(), any(), any(), eq("Banho e Tosa"))).thenReturn(List.of(meiaHora(dia.atTime(10, 0))));
        when(repository.horariosPropostosDoServico(eq(prestador.getId()), any(), any(), any(), eq("Banho e Tosa"))).thenReturn(List.of());

        assertThat(service.horariosOcupados(prestador.getId(), dia, " Banho e Tosa")).containsExactly("10:00");
        verify(repository, never()).horariosOcupados(any(), any(), any(), any());
    }

    @Test
    void horariosOcupados_comServico_contaTodosQuandoNaoAtendeJuntos() {
        prestador.getPrestador().setServicos("Consulta, Banho e Tosa");
        LocalDate dia = LocalDate.of(2026, 11, 10);
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(repository.horariosOcupados(eq(prestador.getId()), any(), any(), any())).thenReturn(List.of(meiaHora(dia.atTime(10, 0))));

        assertThat(service.horariosOcupados(prestador.getId(), dia, "Banho e Tosa")).containsExactly("10:00");
        verify(repository, never()).horariosOcupadosDoServico(any(), any(), any(), any(), any());
    }

    @Test
    void horariosConfirmados_comServico_contaSoOMesmoServicoQuandoAtendeJuntos() {
        atendeServicosJuntos();
        LocalDate dia = LocalDate.of(2026, 11, 10);
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(repository.horariosOcupadosDoServico(prestador.getId(), List.of(AppointmentStatus.CONFIRMADO), dia.atStartOfDay(), dia.plusDays(1).atStartOfDay(), "Consulta"))
                .thenReturn(List.of(meiaHora(dia.atTime(9, 0))));

        assertThat(service.horariosConfirmados(prestador.getId(), dia, "Consulta")).containsExactly("09:00");
    }

    @Test
    void cancelar_confirmadoDentroDoPrazoDoProfissional_eRecusadoParaOTutor_masNaoParaOProfissional() {
        prestador.getPrestador().setAntecedenciaCancelamentoHoras(24);
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHora(LocalDateTime.now().plusHours(10));
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findById(1L)).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> service.atualizarStatus(1L, "CANCELADO", tutor.getEmail()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("24 horas");

        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));
        assertThat(service.atualizarStatus(1L, "CANCELADO", prestador.getEmail()).getStatus()).isEqualTo("CANCELADO");
    }

    @Test
    void cancelar_pedidoAindaNaoConfirmado_ouForaDoPrazo_eLivreParaOTutor() {
        prestador.getPrestador().setAntecedenciaCancelamentoHoras(24);
        AppointmentModel pedido = agendamento(AppointmentStatus.AGENDADO);
        pedido.setDataHora(LocalDateTime.now().plusHours(2));
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findById(1L)).thenReturn(Optional.of(pedido));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));
        assertThat(service.atualizarStatus(1L, "CANCELADO", tutor.getEmail()).getStatus()).isEqualTo("CANCELADO");

        AppointmentModel longe = agendamento(AppointmentStatus.CONFIRMADO);
        longe.setDataHora(LocalDateTime.now().plusDays(3));
        when(repository.findById(1L)).thenReturn(Optional.of(longe));
        assertThat(service.atualizarStatus(1L, "CANCELADO", tutor.getEmail()).getStatus()).isEqualTo("CANCELADO");
    }

    @Test
    void remarcar_confirmadoDentroDoPrazo_eRecusadoParaOTutor() {
        prestador.getPrestador().setAntecedenciaCancelamentoHoras(12);
        AppointmentModel app = agendamento(AppointmentStatus.CONFIRMADO);
        app.setDataHora(LocalDateTime.now().plusHours(3));
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(repository.findByIdAndTutor_Id(1L, tutor.getId())).thenReturn(Optional.of(app));
        AppointmentRequestDTO nova = new AppointmentRequestDTO();
        nova.setDataHora(LocalDateTime.now().plusDays(4));

        assertThatThrownBy(() -> service.atualizar(1L, nova, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("remarcar");
    }

    @Test
    void naoCompareceu_soOProfissional_eSoDepoisDoHorario() {
        AppointmentModel futuro = agendamento(AppointmentStatus.CONFIRMADO);
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(1L)).thenReturn(Optional.of(futuro));
        assertThatThrownBy(() -> service.atualizarStatus(1L, "NAO_COMPARECEU", prestador.getEmail()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("depois do horário");

        AppointmentModel passado = agendamento(AppointmentStatus.CONFIRMADO);
        passado.setDataHora(LocalDateTime.now().minusDays(1));
        when(repository.findById(1L)).thenReturn(Optional.of(passado));
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        assertThatThrownBy(() -> service.atualizarStatus(1L, "NAO_COMPARECEU", tutor.getEmail())).isInstanceOf(ForbiddenException.class);

        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));
        assertThat(service.atualizarStatus(1L, "NAO_COMPARECEU", prestador.getEmail()).getStatus()).isEqualTo("NAO_COMPARECEU");
        verify(notificacaoService).notificar(eq(tutor), any(), contains("não compareceu"), anyString());
    }

    @Test
    void criar_semanal_criaUmPorSemanaNaMesmaSerieComUmAvisoSo() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));
        AppointmentRequestDTO pedido = dto(pet.getId(), prestador.getId(), tutor.getId());
        pedido.setRepetirSemanas(3);

        service.criar(pedido, tutor.getEmail());

        ArgumentCaptor<AppointmentModel> salvos = ArgumentCaptor.forClass(AppointmentModel.class);
        verify(repository, times(3)).save(salvos.capture());
        List<AppointmentModel> lista = salvos.getAllValues();
        assertThat(lista.get(2).getDataHora()).isEqualTo(pedido.getDataHora().plusWeeks(2));
        assertThat(lista).extracting(AppointmentModel::getSerie).doesNotContainNull().containsOnly(lista.get(0).getSerie());
        verify(notificacaoService).notificar(eq(prestador), any(), contains("toda semana por 3 semanas"), anyString());
    }

    @Test
    void criar_semanal_comUmaSemanaOcupada_naoCriaNenhumEDizADataQueFalhou() {
        when(userRepository.findByEmail(tutor.getEmail())).thenReturn(Optional.of(tutor));
        when(userRepository.findById(prestador.getId())).thenReturn(Optional.of(prestador));
        when(petRepository.findById(pet.getId())).thenReturn(Optional.of(pet));
        AppointmentRequestDTO pedido = dto(pet.getId(), prestador.getId(), tutor.getId());
        pedido.setRepetirSemanas(3);
        LocalDateTime ocupada = pedido.getDataHora().plusWeeks(1);
        when(repository.existeConflito(eq(prestador.getId()), any(), any(), any(), any())).thenAnswer(inv -> ocupada.equals(inv.getArgument(2)));

        assertThatThrownBy(() -> service.criar(pedido, tutor.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(ocupada.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")));
        verify(repository, never()).save(any(AppointmentModel.class));
    }

    @Test
    void status_comSerie_aplicaAosProximosNoMesmoStatus() {
        AppointmentModel este = agendamento(AppointmentStatus.AGENDADO);
        este.setSerie("s1");
        AppointmentModel proximo = agendamento(AppointmentStatus.AGENDADO);
        proximo.setId(2L);
        proximo.setSerie("s1");
        proximo.setDataHora(este.getDataHora().plusWeeks(1));
        AppointmentModel jaCancelado = agendamento(AppointmentStatus.CANCELADO);
        jaCancelado.setId(3L);
        jaCancelado.setSerie("s1");
        jaCancelado.setDataHora(este.getDataHora().plusWeeks(2));
        when(userRepository.findByEmail(prestador.getEmail())).thenReturn(Optional.of(prestador));
        when(repository.findById(1L)).thenReturn(Optional.of(este));
        when(repository.findBySerieAndDataHoraGreaterThanEqualOrderByDataHoraAsc("s1", este.getDataHora()))
                .thenReturn(List.of(este, proximo, jaCancelado));
        when(repository.save(any(AppointmentModel.class))).thenAnswer(inv -> inv.getArgument(0));

        service.atualizarStatus(1L, "CONFIRMADO", true, prestador.getEmail());

        assertThat(proximo.getStatus()).isEqualTo(AppointmentStatus.CONFIRMADO);
        assertThat(jaCancelado.getStatus()).isEqualTo(AppointmentStatus.CANCELADO);
        verify(notificacaoService).notificar(eq(tutor), any(), contains("e os 1 seguintes da série"), anyString());
    }
}
