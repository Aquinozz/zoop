package pet_link.utils;

import org.junit.jupiter.api.Test;
import pet_link.exceptions.BadRequestException;
import pet_link.models.HorarioDia;
import pet_link.models.HorarioServico;
import pet_link.models.PrecoServico;
import pet_link.models.PrestadorModel;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DisponibilidadeTest {

    /** Segunda-feira, 12/10/2026. */
    private static final LocalDate SEGUNDA = LocalDate.of(2026, 10, 12);

    private static HorarioDia dia(DayOfWeek dia, String abre, String fecha) {
        return new HorarioDia(dia, LocalTime.parse(abre), LocalTime.parse(fecha));
    }

    private static List<HorarioDia> semanaComSabadoCurto() {
        List<HorarioDia> semana = new ArrayList<>();
        for (int d = 1; d <= 5; d++) semana.add(dia(DayOfWeek.of(d), "08:00", "18:00"));
        semana.add(dia(DayOfWeek.SATURDAY, "08:00", "13:00"));
        return semana;
    }

    private static PrestadorModel prestador(List<HorarioDia> semana) {
        PrestadorModel prestador = new PrestadorModel();
        prestador.getHorarios().addAll(semana);
        return prestador;
    }

    @Test
    void texto_juntaDiasSeguidosComOMesmoHorario() {
        assertThat(Disponibilidade.texto(semanaComSabadoCurto())).isEqualTo("Seg a Sex: 08h às 18h | Sáb: 08h às 13h");
        assertThat(Disponibilidade.texto(List.of(dia(DayOfWeek.SUNDAY, "10:00", "16:30"), dia(DayOfWeek.MONDAY, "09:00", "12:00"), dia(DayOfWeek.WEDNESDAY, "09:00", "12:00"))))
                .isEqualTo("Seg: 09h às 12h | Qua: 09h às 12h | Dom: 10h às 16h30");
    }

    @Test
    void validar_recusaAberturaDepoisDoFechamento() {
        assertThatThrownBy(() -> Disponibilidade.validar(List.of(dia(DayOfWeek.MONDAY, "18:00", "08:00")))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void doisPeriodosNoMesmoDia_valemParaOAlmoco() {
        List<HorarioDia> comAlmoco = List.of(dia(DayOfWeek.MONDAY, "14:00", "18:00"), dia(DayOfWeek.MONDAY, "08:00", "12:00"), dia(DayOfWeek.TUESDAY, "08:00", "12:00"), dia(DayOfWeek.TUESDAY, "14:00", "18:00"));
        assertThat(Disponibilidade.validar(comAlmoco)).extracting(HorarioDia::getAbre).containsExactly(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(8, 0), LocalTime.of(14, 0));
        assertThat(Disponibilidade.texto(comAlmoco)).isEqualTo("Seg a Ter: 08h às 12h e 14h às 18h");

        PrestadorModel prestador = prestador(comAlmoco);
        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(11, 30), 30)).doesNotThrowAnyException();
        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(14, 0), 30)).doesNotThrowAnyException();
        // 12:00 e 13:30 caem no intervalo; 11:45 não cabe até o meio-dia.
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(12, 0), 30)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(13, 30), 30)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(11, 45), 30)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void periodosSobrepostosOuTresNoMesmoDia_saoRecusados() {
        assertThatThrownBy(() -> Disponibilidade.validar(List.of(dia(DayOfWeek.MONDAY, "08:00", "13:00"), dia(DayOfWeek.MONDAY, "12:00", "18:00"))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("sobrepor");
        assertThatThrownBy(() -> Disponibilidade.validar(List.of(dia(DayOfWeek.MONDAY, "08:00", "10:00"), dia(DayOfWeek.MONDAY, "11:00", "13:00"), dia(DayOfWeek.MONDAY, "14:00", "18:00"))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("no máximo 2");
    }

    @Test
    void validarBloqueios_descartaDatasPassadas() {
        LocalDate amanha = LocalDate.now().plusDays(1);
        assertThat(Disponibilidade.validarBloqueios(List.of(LocalDate.now().minusDays(3), amanha, amanha))).containsExactly(amanha);
    }

    @Test
    void exigirAtendimento_respeitaOPeriodoDoDia() {
        PrestadorModel prestador = prestador(semanaComSabadoCurto());

        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(8, 0), 30)).doesNotThrowAnyException();
        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(17, 30), 30)).doesNotThrowAnyException();
        // 17:45 + 30 min passa do fechamento às 18:00.
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(17, 45), 30)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(7, 30), 30)).isInstanceOf(BadRequestException.class);
        // Sábado fecha às 13h; domingo não atende.
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.plusDays(5).atTime(14, 0), 30)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.plusDays(6).atTime(10, 0), 30)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void exigirAtendimento_recusaDataBloqueada_mesmoDentroDoHorario() {
        PrestadorModel prestador = prestador(semanaComSabadoCurto());
        prestador.getDiasBloqueados().add(SEGUNDA);

        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(10, 0), 30))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("nesta data");
        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.plusDays(1).atTime(10, 0), 30)).doesNotThrowAnyException();
    }

    @Test
    void exigirAtendimento_semSemanaCadastrada_aceitaQualquerHorario() {
        PrestadorModel prestador = prestador(List.of());

        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, LocalDateTime.of(2026, 10, 18, 6, 0), 30)).doesNotThrowAnyException();
    }

    private static PrestadorModel comBanhoETosaSoNaTercaDeManha() {
        PrestadorModel prestador = prestador(semanaComSabadoCurto());
        prestador.setServicos("Consulta, Banho e Tosa");
        prestador.getHorariosPorServico().add(new HorarioServico("Banho e Tosa", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0)));
        return prestador;
    }

    @Test
    void exigirAtendimento_servicoComHorarioProprio_usaOHorarioDele() {
        PrestadorModel prestador = comBanhoETosaSoNaTercaDeManha();
        LocalDate terca = SEGUNDA.plusDays(1);

        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, terca.atTime(9, 0), 30, "banho e tosa")).doesNotThrowAnyException();
        // Fora do horário do serviço, mesmo dentro da semana de atendimento.
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, terca.atTime(14, 0), 30, "Banho e Tosa"))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("serviço");
        assertThatThrownBy(() -> Disponibilidade.exigirAtendimento(prestador, SEGUNDA.atTime(10, 0), 30, "Banho e Tosa"))
                .isInstanceOf(BadRequestException.class);
        // O serviço sem horário próprio (e o agendamento sem serviço) seguem a semana.
        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, terca.atTime(14, 0), 30, "Consulta")).doesNotThrowAnyException();
        assertThatCode(() -> Disponibilidade.exigirAtendimento(prestador, terca.atTime(14, 0), 30, null)).doesNotThrowAnyException();
    }

    @Test
    void validarPorServico_guardaONomeDaListaERecusaServicoQueNaoExiste() {
        List<String> servicos = List.of("Consulta", "Banho e Tosa");

        assertThat(Disponibilidade.validarPorServico(List.of(new HorarioServico(" banho e tosa", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))), servicos))
                .extracting(HorarioServico::getServico).containsExactly("Banho e Tosa");
        assertThatThrownBy(() -> Disponibilidade.validarPorServico(List.of(new HorarioServico("Cirurgia", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))), servicos))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Cirurgia");
        // As regras da semana valem para cada serviço, e o erro diz de qual.
        assertThatThrownBy(() -> Disponibilidade.validarPorServico(List.of(
                new HorarioServico("Banho e Tosa", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0)),
                new HorarioServico("Banho e Tosa", DayOfWeek.TUESDAY, LocalTime.of(11, 0), LocalTime.of(13, 0))), servicos))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Banho e Tosa").hasMessageContaining("sobrepor");
    }

    @Test
    void servicoOferecido_ignoraMaiusculasEEspacos() {
        PrestadorModel prestador = comBanhoETosaSoNaTercaDeManha();

        assertThat(Disponibilidade.servicoOferecido(prestador, " BANHO E TOSA ")).contains("Banho e Tosa");
        assertThat(Disponibilidade.servicoOferecido(prestador, "Cirurgia")).isEmpty();
        assertThat(Disponibilidade.servicos(prestador)).containsExactly("Consulta", "Banho e Tosa");
    }

    @Test
    void validarPrecos_usaAGrafiaDoServico_arredondaCentavos_eRecusaOInvalido() {
        List<String> servicos = List.of("Consulta", "Banho e Tosa");
        var precos = Disponibilidade.validarPrecos(
                List.of(new PrecoServico(" banho e tosa ", new BigDecimal("59.999")), new PrecoServico("Consulta", new BigDecimal("150"), true)),
                servicos);

        assertThat(precos).containsExactly(
                new PrecoServico("Banho e Tosa", new BigDecimal("60.00")),
                new PrecoServico("Consulta", new BigDecimal("150.00"), true));
        assertThat(Disponibilidade.precoMinimo(precos)).isEqualByComparingTo("60");
        assertThat(Disponibilidade.precoMinimo(List.of())).isNull();

        assertThatThrownBy(() -> Disponibilidade.validarPrecos(List.of(new PrecoServico("Cirurgia", BigDecimal.TEN)), servicos))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Disponibilidade.validarPrecos(List.of(new PrecoServico("Consulta", BigDecimal.ZERO)), servicos))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Disponibilidade.validarPrecos(List.of(new PrecoServico("Consulta", new BigDecimal("100000"))), servicos))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Disponibilidade.validarPrecos(
                List.of(new PrecoServico("Consulta", BigDecimal.TEN), new PrecoServico("consulta", BigDecimal.ONE)), servicos))
                .isInstanceOf(BadRequestException.class);
    }
}
