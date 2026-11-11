package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.NotificacaoTipo;
import pet_link.models.AppointmentModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Lembra tutor e profissional dos atendimentos confirmados: um na véspera (até 24 h antes) e outro pouco antes
 * (até 2 h antes). Cada lembrete guarda o horário para o qual saiu; remarcado, ele sai de novo para o horário novo.
 */
// ponytail: roda em cada instância; com mais de uma, travar a rodada (ShedLock ou "select ... for update skip locked").
@Slf4j
@Service
@RequiredArgsConstructor
public class LembreteService {

    static final long HORAS_VESPERA = 24;
    static final long HORAS_PROXIMO = 2;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private final AppointmentRepository repository;
    private final NotificacaoService notificacaoService;

    /** A cada 5 minutos. No plano grátis do Render o servidor dorme sem acesso, e a rodada só volta quando ele acorda. */
    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    public void enviarPendentes() {
        int enviados = enviar(LocalDateTime.now());
        if (enviados > 0) log.info("{} lembrete(s) de atendimento enviados", enviados);
    }

    @Transactional
    public int enviar(LocalDateTime agora) {
        int enviados = 0;
        for (AppointmentModel agendamento : repository.findByStatusAndDataHoraBetween(AppointmentStatus.CONFIRMADO, agora, agora.plusHours(HORAS_VESPERA))) {
            LocalDateTime horario = agendamento.getDataHora();
            if (!horario.isAfter(agora.plusHours(HORAS_PROXIMO))) {
                if (Objects.equals(agendamento.getLembreteProximoPara(), horario)) continue;
                // Quem agendou em cima da hora recebe só este; o da véspera não sai depois.
                agendamento.setLembreteProximoPara(horario);
                agendamento.setLembreteVesperaPara(horario);
            } else {
                if (Objects.equals(agendamento.getLembreteVesperaPara(), horario)) continue;
                agendamento.setLembreteVesperaPara(horario);
            }
            avisar(agendamento, agora);
            enviados++;
        }
        return enviados;
    }

    private void avisar(AppointmentModel agendamento, LocalDateTime agora) {
        Users tutor = agendamento.getTutor();
        Users prestador = agendamento.getPrestador();
        String servico = agendamento.getServico() == null || agendamento.getServico().isBlank() ? "Atendimento" : agendamento.getServico();
        String quando = quando(agendamento.getDataHora(), agora);
        String pet = agendamento.getPet() == null ? "" : " (" + agendamento.getPet().getNome() + ")";
        String nomePrestador = prestador.getPrestador() != null ? prestador.getPrestador().getNome() : prestador.getNome();
        notificacaoService.notificar(tutor, NotificacaoTipo.CONFIRMACAO,
                "Lembrete: " + servico + " " + quando + " com " + nomePrestador + pet + ".", "/tutor/agendamentos");
        notificacaoService.notificar(prestador, NotificacaoTipo.CONFIRMACAO,
                "Lembrete: " + servico + " " + quando + " com " + tutor.getNome() + pet + ".", "/profissional/agenda");
    }

    /** "hoje às 14:00", "amanhã às 09:30" ou "em 12/11 às 08:00". */
    static String quando(LocalDateTime horario, LocalDateTime agora) {
        String dia = horario.toLocalDate().equals(agora.toLocalDate()) ? "hoje"
                : horario.toLocalDate().equals(agora.toLocalDate().plusDays(1)) ? "amanhã"
                : "em " + horario.format(DIA);
        return dia + " às " + horario.format(HORA);
    }
}
