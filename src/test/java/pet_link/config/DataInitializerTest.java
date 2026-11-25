package pet_link.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pet_link.models.AppointmentModel;
import pet_link.models.Users;
import pet_link.enums.AppointmentStatus;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        // No H2 o esquema sai das entidades; as migrações são do Postgres e rodam no teste de contexto do CI.
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "ADMIN_PASSWORD=senha-do-teste"
})
@Import(DataInitializer.class)
class DataInitializerTest {

    @Autowired
    private DataInitializer dataInitializer;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @TestConfiguration
    static class Config {
        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    @Test
    void run_criaUsuarioAdminComRoleAdmin() throws Exception {
        dataInitializer.run();

        Users admin = userRepository.findByEmail("admin@petlink.com").orElseThrow();

        assertThat(admin.getRoles())
                .hasSize(1)
                .anyMatch(r -> r.getAuthority().equals("ROLE_ADMIN"));
        assertThat(passwordEncoder.matches("senha-do-teste", admin.getSenha())).isTrue();
    }

    @Test
    void run_semAdminPassword_naoCriaOAdmin_eNaoFalha() throws Exception {
        // O admin padrão já nasce na subida do contexto de teste; por isso o teste usa um e-mail que ainda não existe.
        Object email = ReflectionTestUtils.getField(dataInitializer, "adminEmail");
        Object senha = ReflectionTestUtils.getField(dataInitializer, "adminPassword");
        ReflectionTestUtils.setField(dataInitializer, "adminEmail", "outro-admin@teste.com");
        ReflectionTestUtils.setField(dataInitializer, "adminPassword", "");
        try {
            dataInitializer.run();
        } finally {
            ReflectionTestUtils.setField(dataInitializer, "adminEmail", email);
            ReflectionTestUtils.setField(dataInitializer, "adminPassword", senha);
        }

        assertThat(userRepository.findByEmail("outro-admin@teste.com")).isEmpty();
    }

    @Test
    void run_criaOsDozeProfissionaisDeDemonstracao_semDuplicarAoReiniciar() throws Exception {
        dataInitializer.run();
        dataInitializer.run();

        var profissionais = userRepository.findAll().stream().filter(u -> u.getPrestador() != null).toList();
        assertThat(profissionais).hasSize(12);
        Users clinica = userRepository.findByEmail("clinica@petfeliz.com").orElseThrow();
        assertThat(clinica.getPrestador().getHorarioFuncionamento()).isEqualTo("Seg a Sex: 08h às 18h | Sáb: 08h às 13h");
    }

    @Test
    void run_criaUmAtendimentoPassadoConfirmado_semDuplicarAoReiniciar() throws Exception {
        dataInitializer.run();
        dataInitializer.run();

        Users bianca = userRepository.findByEmail("bianca@email.com").orElseThrow();
        var passados = appointmentRepository.findAll().stream()
                .filter(a -> a.getTutor().getId().equals(bianca.getId()))
                // Antes de hoje: o de hoje às 17h também fica no passado quando o teste roda à noite.
                .filter(a -> a.getStatus() == AppointmentStatus.CONFIRMADO && a.getDataHora().isBefore(LocalDate.now().atStartOfDay()))
                .toList();
        assertThat(passados).hasSize(1);
        assertThat(passados.get(0).getPrestador().getEmail()).isEqualTo("clinica@petfeliz.com");
    }

    @Test
    void run_atendimentoPassadoRecriado_nuncaNoMesmoHorarioDoAnterior() throws Exception {
        // O bug: o de ontem é finalizado (pelo profissional ou pelo teste ponta a ponta), o sistema reinicia e o novo
        // nascia de novo às 10h. Três vezes seguidas deixavam quatro atendimentos às 10h no mesmo dia.
        // Finaliza tudo o que já passou (à noite, o de hoje às 17h também), senão o de ontem não é recriado.
        dataInitializer.run();
        for (int reinicio = 0; reinicio < 3; reinicio++) {
            appointmentRepository.findAll().stream()
                    .filter(a -> a.getStatus() == AppointmentStatus.CONFIRMADO && a.getDataHora().isBefore(LocalDateTime.now()))
                    .forEach(a -> {
                        a.setStatus(AppointmentStatus.FINALIZADO);
                        appointmentRepository.save(a);
                    });
            dataInitializer.run();
        }

        var deOntem = appointmentRepository.findAll().stream()
                .filter(a -> a.getDataHora().toLocalDate().equals(LocalDate.now().minusDays(1)))
                .map(AppointmentModel::getDataHora)
                .toList();
        assertThat(deOntem).hasSize(4).doesNotHaveDuplicates();
        assertThat(deOntem).allMatch(horario -> horario.getMinute() == 0 && horario.getHour() >= 10 && horario.getHour() <= 17);
    }

    @Test
    void run_criaUmAtendimentoConfirmadoParaHoje_semDuplicarAoReiniciar() throws Exception {
        dataInitializer.run();
        dataInitializer.run();

        var deHoje = appointmentRepository.findAll().stream()
                .filter(a -> a.getDataHora().toLocalDate().equals(LocalDate.now()))
                .toList();
        assertThat(deHoje).hasSize(1);
        assertThat(deHoje.get(0).getStatus()).isEqualTo(AppointmentStatus.CONFIRMADO);
        // Já passou: o profissional pode finalizar na hora (só no dia e a partir do horário marcado).
        assertThat(deHoje.get(0).getDataHora()).isBefore(java.time.LocalDateTime.now());
        assertThat(deHoje.get(0).getPrestador().getEmail()).isEqualTo("clinica@petfeliz.com");
    }
}
