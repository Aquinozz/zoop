package pet_link.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.dtos.RelatorioProfissionalDTO;
import pet_link.enums.AppointmentStatus;
import pet_link.exceptions.BadRequestException;
import pet_link.models.AppointmentModel;
import pet_link.models.PetModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.ReviewRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RelatorioServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RelatorioService service;

    private Users profissional;
    private final LocalDate de = LocalDate.of(2026, 10, 1);
    private final LocalDate ate = LocalDate.of(2026, 10, 7);

    @BeforeEach
    void setUp() {
        profissional = new Users();
        profissional.setId(5L);
        profissional.setEmail("vet@email.com");
    }

    private static List<Object[]> linhas(Object[]... linhas) {
        return List.of(linhas);
    }

    @Test
    void profissional_calculaResumoTaxasESerieDoPeriodo() {
        LocalDateTime inicio = de.atStartOfDay();
        LocalDateTime fim = ate.plusDays(1).atStartOfDay();
        when(userRepository.findByEmail("vet@email.com")).thenReturn(Optional.of(profissional));
        when(appointmentRepository.contarPorStatus(5L, inicio, fim)).thenReturn(linhas(
                new Object[]{AppointmentStatus.FINALIZADO, 5L},
                new Object[]{AppointmentStatus.CANCELADO, 2L},
                new Object[]{AppointmentStatus.AGENDADO, 1L}));
        when(appointmentRepository.contarClientesPetsEDomiciliares(5L, inicio, fim)).thenReturn(linhas(new Object[]{4L, 6L, 3L}));
        when(appointmentRepository.contarClientesNovos(5L, inicio, fim)).thenReturn(2L);
        when(appointmentRepository.contarPorServico(5L, inicio, fim)).thenReturn(linhas(
                new Object[]{"Consulta", 5L}, new Object[]{null, 2L}, new Object[]{"  ", 1L}));
        when(appointmentRepository.contarPorDiaEStatus(5L, inicio, fim)).thenReturn(linhas(
                new Object[]{LocalDate.of(2026, 10, 2), AppointmentStatus.FINALIZADO, 3L},
                new Object[]{LocalDate.of(2026, 10, 2), AppointmentStatus.CANCELADO, 1L},
                new Object[]{java.sql.Date.valueOf("2026-10-05"), AppointmentStatus.AGENDADO, 1L}));
        when(appointmentRepository.contarPorCliente(eq(5L), eq(inicio), eq(fim), any())).thenReturn(linhas(new Object[]{"Bianca", 4L}));
        when(reviewRepository.contarPorNota(5L, inicio, fim)).thenReturn(linhas(new Object[]{5, 3L}, new Object[]{4, 1L}));

        RelatorioProfissionalDTO r = service.profissional("vet@email.com", de, ate);

        assertThat(r.resumo().total()).isEqualTo(8);
        assertThat(r.resumo().finalizados()).isEqualTo(5);
        assertThat(r.resumo().pendentes()).isEqualTo(1);
        assertThat(r.resumo().taxaConclusao()).isEqualTo(62.5);
        assertThat(r.resumo().taxaCancelamento()).isEqualTo(25.0);
        assertThat(r.resumo().clientesAtendidos()).isEqualTo(4);
        assertThat(r.resumo().clientesNovos()).isEqualTo(2);
        assertThat(r.resumo().petsAtendidos()).isEqualTo(6);
        assertThat(r.resumo().domiciliares()).isEqualTo(3);
        assertThat(r.resumo().notaMedia()).isEqualTo(4.8);
        assertThat(r.resumo().totalAvaliacoes()).isEqualTo(4);

        assertThat(r.periodo().granularidade()).isEqualTo("DIA");
        assertThat(r.serie()).hasSize(7);
        assertThat(r.serie().get(1)).isEqualTo(new RelatorioProfissionalDTO.PontoSerie("02/10", 4, 3, 1));
        assertThat(r.serie().get(4)).isEqualTo(new RelatorioProfissionalDTO.PontoSerie("05/10", 1, 0, 0));
        assertThat(r.serie().get(0).total()).isZero();

        assertThat(r.porStatus()).extracting(RelatorioProfissionalDTO.StatusTotal::status)
                .containsExactly("AGENDADO", "CONFIRMADO", "FINALIZADO", "CANCELADO", "NAO_COMPARECEU");
        assertThat(r.porServico()).containsExactly(
                new RelatorioProfissionalDTO.ServicoTotal("Consulta", 5),
                new RelatorioProfissionalDTO.ServicoTotal("Não informado", 3));
        assertThat(r.topClientes()).containsExactly(new RelatorioProfissionalDTO.ClienteTotal("Bianca", 4));
        assertThat(r.distribuicaoNotas()).extracting(RelatorioProfissionalDTO.NotaTotal::nota).containsExactly(5, 4, 3, 2, 1);
    }

    @Test
    void profissional_semAtendimentos_naoDividePorZero() {
        when(userRepository.findByEmail("vet@email.com")).thenReturn(Optional.of(profissional));

        RelatorioProfissionalDTO r = service.profissional("vet@email.com", de, ate);

        assertThat(r.resumo().total()).isZero();
        assertThat(r.resumo().taxaConclusao()).isZero();
        assertThat(r.resumo().taxaCancelamento()).isZero();
        assertThat(r.resumo().notaMedia()).isNull();
        assertThat(r.serie()).hasSize(7).allMatch(p -> p.total() == 0);
        verify(appointmentRepository, never()).contarClientesNovos(any(), any(), any());
    }

    @Test
    void serie_periodoLongo_agrupaPorMesEPreencheMesesVazios() {
        var periodo = new RelatorioService.Intervalo(LocalDate.of(2026, 8, 15), LocalDate.of(2026, 10, 10));
        List<Object[]> linhas = linhas(
                new Object[]{LocalDate.of(2026, 8, 20), AppointmentStatus.FINALIZADO, 2L},
                new Object[]{LocalDate.of(2026, 8, 31), AppointmentStatus.CANCELADO, 1L},
                new Object[]{LocalDate.of(2026, 10, 1), AppointmentStatus.CONFIRMADO, 4L});

        var serie = RelatorioService.serie(linhas, periodo, false);

        assertThat(serie).containsExactly(
                new RelatorioProfissionalDTO.PontoSerie("08/2026", 3, 2, 1),
                new RelatorioProfissionalDTO.PontoSerie("09/2026", 0, 0, 0),
                new RelatorioProfissionalDTO.PontoSerie("10/2026", 4, 0, 0));
    }

    @Test
    void resolverPeriodo_semDatasUsaOMesAtual() {
        var periodo = service.resolverPeriodo(null, null, LocalDate.of(2026, 2, 10));

        assertThat(periodo.de()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(periodo.ate()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void resolverPeriodo_recusaInvertidoOuLongoDemais() {
        LocalDate hoje = LocalDate.of(2026, 10, 5);

        assertThatThrownBy(() -> service.resolverPeriodo(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 1), hoje))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.resolverPeriodo(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 10, 1), hoje))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("366");
        assertThat(service.resolverPeriodo(LocalDate.of(2025, 10, 6), LocalDate.of(2026, 10, 6), hoje).dias()).isEqualTo(366);
    }

    @Test
    void celula_escapaSeparadorAspasEFormulas() {
        assertThat(RelatorioService.celula(null)).isEmpty();
        assertThat(RelatorioService.celula("Consulta")).isEqualTo("Consulta");
        assertThat(RelatorioService.celula("Banho; tosa")).isEqualTo("\"Banho; tosa\"");
        assertThat(RelatorioService.celula("Rua \"A\"")).isEqualTo("\"Rua \"\"A\"\"\"");
        assertThat(RelatorioService.celula("=HYPERLINK(\"http://x\")")).startsWith("\"'=HYPERLINK");
        assertThat(RelatorioService.celula("+55 71")).isEqualTo("'+55 71");
        assertThat(RelatorioService.celula("@rex")).isEqualTo("'@rex");
    }

    @Test
    void atendimentosCsv_temBomCabecalhoEUmaLinhaPorAtendimentoEmOrdem() {
        Users tutor = new Users();
        tutor.setNome("Bianca");
        tutor.setEmail("bianca@email.com");
        PetModel pet = new PetModel();
        pet.setNome("Rex");
        pet.setEspecie("Cachorro");
        AppointmentModel depois = atendimento(tutor, pet, LocalDateTime.of(2026, 10, 3, 14, 30), AppointmentStatus.CANCELADO, "Vacinação", false, null);
        AppointmentModel antes = atendimento(tutor, pet, LocalDateTime.of(2026, 10, 2, 9, 0), AppointmentStatus.FINALIZADO, "Consulta", true, "Rua A; nº 10");
        when(userRepository.findByEmail("vet@email.com")).thenReturn(Optional.of(profissional));
        when(appointmentRepository.findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(
                5L, de.atStartOfDay(), ate.plusDays(1).atStartOfDay())).thenReturn(List.of(depois, antes));

        String csv = new String(service.atendimentosCsv("vet@email.com", de, ate), java.nio.charset.StandardCharsets.UTF_8);

        assertThat(csv).startsWith("﻿Data;Hora;Status;Serviço;Pet;Espécie;Tutor;E-mail do tutor;Domiciliar;Endereço\r\n");
        String[] linhas = csv.split("\r\n");
        assertThat(linhas).hasSize(3);
        assertThat(linhas[1]).isEqualTo("02/10/2026;09:00;Concluído;Consulta;Rex;Cachorro;Bianca;bianca@email.com;Sim;\"Rua A; nº 10\"");
        assertThat(linhas[2]).isEqualTo("03/10/2026;14:30;Cancelado;Vacinação;Rex;Cachorro;Bianca;bianca@email.com;Não;");
        assertThat(service.nomeArquivoCsv(de, ate)).isEqualTo("atendimentos-2026-10-01-a-2026-10-07.csv");
    }

    private AppointmentModel atendimento(Users tutor, PetModel pet, LocalDateTime quando, AppointmentStatus status,
                                         String servico, boolean domiciliar, String endereco) {
        AppointmentModel a = new AppointmentModel();
        a.setTutor(tutor);
        a.setPet(pet);
        a.setDataHora(quando);
        a.setStatus(status);
        a.setServico(servico);
        a.setAtendimentoDomiciliar(domiciliar);
        a.setEnderecoAtendimento(endereco);
        return a;
    }
}
