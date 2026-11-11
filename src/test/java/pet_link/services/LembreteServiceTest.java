package pet_link.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.NotificacaoTipo;
import pet_link.models.AppointmentModel;
import pet_link.models.PetModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LembreteServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 10, 10, 0);

    @Mock
    private AppointmentRepository repository;
    @Mock
    private NotificacaoService notificacaoService;

    @InjectMocks
    private LembreteService service;

    private final Users tutor = Users.builder().id(1L).nome("Bianca").email("b@x").senha("x").build();
    private final Users prestador = Users.builder().id(2L).nome("Clínica").email("c@x").senha("x").build();

    private AppointmentModel agendamento(LocalDateTime dataHora) {
        AppointmentModel agendamento = new AppointmentModel();
        agendamento.setTutor(tutor);
        agendamento.setPrestador(prestador);
        agendamento.setDataHora(dataHora);
        agendamento.setServico("Banho");
        agendamento.setStatus(AppointmentStatus.CONFIRMADO);
        PetModel rex = new PetModel();
        rex.setNome("Rex");
        agendamento.setPet(rex);
        when(repository.findByStatusAndDataHoraBetween(AppointmentStatus.CONFIRMADO, AGORA, AGORA.plusHours(24))).thenReturn(List.of(agendamento));
        return agendamento;
    }

    @Test
    void vespera_avisaOsDoisUmaVezSo() {
        AppointmentModel amanha = agendamento(AGORA.plusHours(20));

        assertThat(service.enviar(AGORA)).isEqualTo(1);
        assertThat(service.enviar(AGORA)).isZero();

        verify(notificacaoService).notificar(eq(tutor), eq(NotificacaoTipo.CONFIRMACAO), eq("Lembrete: Banho amanhã às 06:00 com Clínica (Rex)."), anyString());
        verify(notificacaoService).notificar(eq(prestador), eq(NotificacaoTipo.CONFIRMACAO), eq("Lembrete: Banho amanhã às 06:00 com Bianca (Rex)."), anyString());
        assertThat(amanha.getLembreteVesperaPara()).isEqualTo(amanha.getDataHora());
        assertThat(amanha.getLembreteProximoPara()).isNull();
    }

    @Test
    void poucoAntes_sai_mesmoDepoisDoDaVespera() {
        AppointmentModel daquiAPouco = agendamento(AGORA.plusMinutes(90));
        daquiAPouco.setLembreteVesperaPara(daquiAPouco.getDataHora());

        assertThat(service.enviar(AGORA)).isEqualTo(1);

        verify(notificacaoService).notificar(eq(tutor), any(), eq("Lembrete: Banho hoje às 11:30 com Clínica (Rex)."), anyString());
        assertThat(service.enviar(AGORA)).isZero();
    }

    @Test
    void remarcado_lembraDeNovoParaONovoHorario() {
        AppointmentModel remarcado = agendamento(AGORA.plusHours(20));
        remarcado.setLembreteVesperaPara(AGORA.plusHours(5));

        assertThat(service.enviar(AGORA)).isEqualTo(1);
        verify(notificacaoService, times(2)).notificar(any(), any(), anyString(), anyString());
    }

    @Test
    void jaAvisado_naoRepete() {
        AppointmentModel avisado = agendamento(AGORA.plusHours(20));
        avisado.setLembreteVesperaPara(avisado.getDataHora());

        assertThat(service.enviar(AGORA)).isZero();
        verify(notificacaoService, never()).notificar(any(), any(), anyString(), anyString());
    }

    @Test
    void quando_hojeAmanhaOuData() {
        assertThat(LembreteService.quando(AGORA.plusHours(3), AGORA)).isEqualTo("hoje às 13:00");
        assertThat(LembreteService.quando(AGORA.plusDays(2), AGORA)).isEqualTo("em 12/11 às 10:00");
    }
}
