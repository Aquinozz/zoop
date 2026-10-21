package pet_link.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pet_link.models.Users;
import pet_link.enums.AppointmentStatus;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        // No H2 o esquema sai das entidades; as migrações são do Postgres e rodam no teste de contexto do CI.
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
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
        assertThat(passwordEncoder.matches("admin123", admin.getSenha())).isTrue();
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
    void run_criaUmAtendimentoConfirmadoParaHoje_semDuplicarAoReiniciar() throws Exception {
        dataInitializer.run();
        dataInitializer.run();

        var deHoje = appointmentRepository.findAll().stream()
                .filter(a -> a.getDataHora().toLocalDate().equals(LocalDate.now()))
                .toList();
        assertThat(deHoje).hasSize(1);
        assertThat(deHoje.get(0).getStatus()).isEqualTo(AppointmentStatus.CONFIRMADO);
        assertThat(deHoje.get(0).getPrestador().getEmail()).isEqualTo("clinica@petfeliz.com");
    }
}
