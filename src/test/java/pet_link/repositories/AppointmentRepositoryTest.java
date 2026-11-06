package pet_link.repositories;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import pet_link.enums.AppointmentStatus;
import pet_link.models.AppointmentModel;
import pet_link.models.Users;
import pet_link.utils.Intervalo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        // No H2 o esquema sai das entidades; as migrações são do Postgres e rodam no teste de contexto do CI.
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AppointmentRepositoryTest {

    private static final List<AppointmentStatus> ATIVOS = List.of(AppointmentStatus.AGENDADO, AppointmentStatus.CONFIRMADO);
    private static final LocalDate DIA = LocalDate.of(2026, 11, 10);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AppointmentRepository repository;

    private Users prestador;
    private AppointmentModel comProposta;

    @BeforeEach
    void setUp() {
        prestador = userRepository.save(Users.builder().nome("Clínica").email("clinica@test.com").senha("x").build());
        // Marcado às 10h; o profissional propôs 15h e o tutor ainda não respondeu.
        comProposta = salvar(AppointmentStatus.CONFIRMADO, DIA.atTime(10, 0), DIA.atTime(15, 0));
        // Cancelado: a proposta dele não reserva mais nada.
        salvar(AppointmentStatus.CANCELADO, DIA.atTime(8, 0), DIA.atTime(17, 0));
    }

    private AppointmentModel salvar(AppointmentStatus status, LocalDateTime dataHora, LocalDateTime proposta) {
        AppointmentModel agendamento = new AppointmentModel();
        agendamento.setPrestador(prestador);
        agendamento.setStatus(status);
        agendamento.setDataHora(dataHora);
        agendamento.setDataHoraProposta(proposta);
        return repository.save(agendamento);
    }

    private boolean conflito(int hora, int minuto, Long ignorarId) {
        LocalDateTime inicio = DIA.atTime(hora, minuto);
        return repository.existeConflito(prestador.getId(), ATIVOS, inicio, inicio.plusMinutes(30), ignorarId);
    }

    @Test
    void existeConflito_contaOHorarioOriginalEOProposto() {
        assertThat(conflito(10, 0, -1L)).isTrue();
        assertThat(conflito(15, 0, -1L)).isTrue();
        assertThat(conflito(12, 0, -1L)).isFalse();
        // Encostado no fim (10h30) ou no começo (9h30) não cruza o atendimento das 10h.
        assertThat(conflito(10, 30, -1L)).isFalse();
        assertThat(conflito(9, 30, -1L)).isFalse();
        // O próprio agendamento não conflita com ele mesmo (remarcar ou aceitar a proposta).
        assertThat(conflito(15, 0, comProposta.getId())).isFalse();
        // Proposta de agendamento cancelado não ocupa o horário.
        assertThat(conflito(17, 0, -1L)).isFalse();
    }

    @Test
    void existeConflito_comparaOPeriodoInteiro() {
        // Passeio de duas horas às 13h: as 14h estão dentro dele; um atendimento das 12h às 13h30 cruza o começo.
        AppointmentModel passeio = new AppointmentModel();
        passeio.setPrestador(prestador);
        passeio.setStatus(AppointmentStatus.AGENDADO);
        passeio.setDataHora(DIA.atTime(13, 0));
        passeio.setDuracaoMinutos(120);
        repository.save(passeio);

        assertThat(conflito(14, 0, -1L)).isTrue();
        assertThat(repository.existeConflito(prestador.getId(), ATIVOS, DIA.atTime(12, 0), DIA.atTime(13, 30), -1L)).isTrue();
        assertThat(conflito(12, 30, -1L)).isFalse();
    }

    @Test
    void horariosPropostos_soDosAgendamentosAtivos() {
        assertThat(repository.horariosPropostos(prestador.getId(), ATIVOS, DIA.atStartOfDay(), DIA.plusDays(1).atStartOfDay()))
                .containsExactly(new Intervalo(DIA.atTime(15, 0), DIA.atTime(15, 30)));
    }
}
