package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.RelatorioProfissionalDTO;
import pet_link.dtos.RelatorioProfissionalDTO.ClienteTotal;
import pet_link.dtos.RelatorioProfissionalDTO.NotaTotal;
import pet_link.dtos.RelatorioProfissionalDTO.Periodo;
import pet_link.dtos.RelatorioProfissionalDTO.PontoSerie;
import pet_link.dtos.RelatorioProfissionalDTO.Resumo;
import pet_link.dtos.RelatorioProfissionalDTO.ServicoTotal;
import pet_link.dtos.RelatorioProfissionalDTO.StatusTotal;
import pet_link.enums.AppointmentStatus;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.AppointmentModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.ReviewRepository;
import pet_link.repositories.UserRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RelatorioService {

    static final int MAX_DIAS = 366;
    static final int LIMITE_DIAS_POR_DIA = 31;
    private static final int TOP_SERVICOS = 8;
    private static final int TOP_CLIENTES = 5;
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final DateTimeFormatter DATA_CSV = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA_CSV = DateTimeFormatter.ofPattern("HH:mm");

    private static final Map<AppointmentStatus, String> ROTULO_STATUS = Map.of(
            AppointmentStatus.AGENDADO, "Aguardando confirmação",
            AppointmentStatus.CONFIRMADO, "Confirmado",
            AppointmentStatus.FINALIZADO, "Concluído",
            AppointmentStatus.CANCELADO, "Cancelado",
            AppointmentStatus.NAO_COMPARECEU, "Não compareceu");

    private final AppointmentRepository appointmentRepository;
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;

    /** Período efetivo: padrão = mês atual; exige de <= ate e no máximo {@value #MAX_DIAS} dias. */
    record Intervalo(LocalDate de, LocalDate ate) {
        LocalDateTime inicio() {
            return de.atStartOfDay();
        }

        LocalDateTime fim() {
            return ate.plusDays(1).atStartOfDay();
        }

        long dias() {
            return ChronoUnit.DAYS.between(de, ate) + 1;
        }
    }

    Intervalo resolverPeriodo(LocalDate de, LocalDate ate, LocalDate hoje) {
        LocalDate inicio = de != null ? de : (ate != null ? ate.withDayOfMonth(1) : hoje.withDayOfMonth(1));
        LocalDate fim = ate != null ? ate : (de != null ? de.withDayOfMonth(de.lengthOfMonth()) : hoje.withDayOfMonth(hoje.lengthOfMonth()));
        if (inicio.isAfter(fim)) {
            throw new BadRequestException("A data inicial do período deve ser anterior ou igual à final.");
        }
        Intervalo intervalo = new Intervalo(inicio, fim);
        if (intervalo.dias() > MAX_DIAS) {
            throw new BadRequestException("O período do relatório deve ter no máximo " + MAX_DIAS + " dias.");
        }
        return intervalo;
    }

    private Users profissional(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    @Transactional(readOnly = true)
    public RelatorioProfissionalDTO profissional(String email, LocalDate de, LocalDate ate) {
        Long prestadorId = profissional(email).getId();
        Intervalo periodo = resolverPeriodo(de, ate, LocalDate.now());
        LocalDateTime inicio = periodo.inicio();
        LocalDateTime fim = periodo.fim();
        log.debug("Gerando relatório do profissional {} de {} a {}", prestadorId, periodo.de(), periodo.ate());

        Map<AppointmentStatus, Long> porStatus = new EnumMap<>(AppointmentStatus.class);
        for (Object[] linha : appointmentRepository.contarPorStatus(prestadorId, inicio, fim)) {
            porStatus.put((AppointmentStatus) linha[0], ((Number) linha[1]).longValue());
        }
        long finalizados = porStatus.getOrDefault(AppointmentStatus.FINALIZADO, 0L);
        long cancelados = porStatus.getOrDefault(AppointmentStatus.CANCELADO, 0L);
        long pendentes = porStatus.getOrDefault(AppointmentStatus.AGENDADO, 0L)
                + porStatus.getOrDefault(AppointmentStatus.CONFIRMADO, 0L);
        long total = finalizados + cancelados + pendentes;

        long clientes = 0;
        long pets = 0;
        long domiciliares = 0;
        List<Object[]> contagens = appointmentRepository.contarClientesPetsEDomiciliares(prestadorId, inicio, fim);
        if (!contagens.isEmpty()) {
            Object[] linha = contagens.get(0);
            clientes = numero(linha[0]);
            pets = numero(linha[1]);
            domiciliares = numero(linha[2]);
        }
        long clientesNovos = total == 0 ? 0 : appointmentRepository.contarClientesNovos(prestadorId, inicio, fim);

        List<NotaTotal> notas = distribuicaoNotas(reviewRepository.contarPorNota(prestadorId, inicio, fim));
        long totalAvaliacoes = notas.stream().mapToLong(NotaTotal::total).sum();
        Double notaMedia = totalAvaliacoes == 0 ? null
                : arredondar(notas.stream().mapToLong(n -> n.nota() * n.total()).sum() / (double) totalAvaliacoes);

        Resumo resumo = new Resumo(total, finalizados, cancelados, pendentes,
                percentual(finalizados, total), percentual(cancelados, total),
                domiciliares, clientes, clientesNovos, pets, notaMedia, totalAvaliacoes);

        List<StatusTotal> statusTotais = new ArrayList<>();
        for (AppointmentStatus status : AppointmentStatus.values()) {
            statusTotais.add(new StatusTotal(status.name(), porStatus.getOrDefault(status, 0L)));
        }

        boolean porDia = periodo.dias() <= LIMITE_DIAS_POR_DIA;
        return new RelatorioProfissionalDTO(
                new Periodo(periodo.de(), periodo.ate(), porDia ? "DIA" : "MES"),
                resumo,
                statusTotais,
                servicos(appointmentRepository.contarPorServico(prestadorId, inicio, fim)),
                serie(appointmentRepository.contarPorDiaEStatus(prestadorId, inicio, fim), periodo, porDia),
                appointmentRepository.contarPorCliente(prestadorId, inicio, fim, PageRequest.of(0, TOP_CLIENTES)).stream()
                        .map(linha -> new ClienteTotal((String) linha[0], numero(linha[1])))
                        .toList(),
                notas);
    }

    private static long numero(Object valor) {
        return valor == null ? 0 : ((Number) valor).longValue();
    }

    static double percentual(long parte, long total) {
        return total == 0 ? 0 : arredondar(parte * 100.0 / total);
    }

    private static double arredondar(double valor) {
        return Math.round(valor * 10) / 10.0;
    }

    /** Agrupa serviços sem nome em "Não informado" e devolve os mais pedidos. */
    static List<ServicoTotal> servicos(List<Object[]> linhas) {
        Map<String, Long> totais = new LinkedHashMap<>();
        for (Object[] linha : linhas) {
            String nome = linha[0] == null || ((String) linha[0]).isBlank() ? "Não informado" : ((String) linha[0]).trim();
            totais.merge(nome, numero(linha[1]), Long::sum);
        }
        return totais.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_SERVICOS)
                .map(e -> new ServicoTotal(e.getKey(), e.getValue()))
                .toList();
    }

    static List<NotaTotal> distribuicaoNotas(List<Object[]> linhas) {
        long[] porNota = new long[6];
        for (Object[] linha : linhas) {
            int nota = ((Number) linha[0]).intValue();
            if (nota >= 1 && nota <= 5) porNota[nota] += numero(linha[1]);
        }
        List<NotaTotal> resultado = new ArrayList<>();
        for (int nota = 5; nota >= 1; nota--) resultado.add(new NotaTotal(nota, porNota[nota]));
        return resultado;
    }

    /** Série contínua do período (dias ou meses sem atendimentos entram com zero). */
    static List<PontoSerie> serie(List<Object[]> linhas, Intervalo periodo, boolean porDia) {
        Map<Object, long[]> baldes = new LinkedHashMap<>();
        if (porDia) {
            for (LocalDate dia = periodo.de(); !dia.isAfter(periodo.ate()); dia = dia.plusDays(1)) baldes.put(dia, new long[3]);
        } else {
            for (YearMonth mes = YearMonth.from(periodo.de()); !mes.isAfter(YearMonth.from(periodo.ate())); mes = mes.plusMonths(1)) baldes.put(mes, new long[3]);
        }
        for (Object[] linha : linhas) {
            LocalDate dia = paraData(linha[0]);
            long[] balde = baldes.get(porDia ? dia : YearMonth.from(dia));
            if (balde == null) continue;
            long quantidade = numero(linha[2]);
            balde[0] += quantidade;
            if (linha[1] == AppointmentStatus.FINALIZADO) balde[1] += quantidade;
            if (linha[1] == AppointmentStatus.CANCELADO) balde[2] += quantidade;
        }
        return baldes.entrySet().stream()
                .map(e -> new PontoSerie(
                        e.getKey() instanceof LocalDate dia ? dia.format(DIA) : ((YearMonth) e.getKey()).format(MES),
                        e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                .toList();
    }

    private static LocalDate paraData(Object valor) {
        if (valor instanceof LocalDate data) return data;
        if (valor instanceof java.sql.Date data) return data.toLocalDate();
        if (valor instanceof LocalDateTime dataHora) return dataHora.toLocalDate();
        return LocalDate.parse(valor.toString().substring(0, 10));
    }

    // ------------------------------------------------------------------ CSV

    /** Nome sugerido para o arquivo exportado. */
    public String nomeArquivoCsv(LocalDate de, LocalDate ate) {
        Intervalo periodo = resolverPeriodo(de, ate, LocalDate.now());
        return "atendimentos-" + periodo.de() + "-a-" + periodo.ate() + ".csv";
    }

    /** Uma linha por atendimento do período, em CSV com ";" e BOM UTF-8 (abre direto no Excel em português). */
    @Transactional(readOnly = true)
    public byte[] atendimentosCsv(String email, LocalDate de, LocalDate ate) {
        Long prestadorId = profissional(email).getId();
        Intervalo periodo = resolverPeriodo(de, ate, LocalDate.now());
        List<AppointmentModel> atendimentos = appointmentRepository
                .findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(prestadorId, periodo.inicio(), periodo.fim())
                .stream()
                .sorted(Comparator.comparing(AppointmentModel::getDataHora))
                .toList();
        return ("﻿" + montarCsv(atendimentos)).getBytes(StandardCharsets.UTF_8);
    }

    static String montarCsv(List<AppointmentModel> atendimentos) {
        StringBuilder csv = new StringBuilder();
        csv.append(String.join(";", "Data", "Hora", "Status", "Serviço", "Pet", "Espécie", "Tutor", "E-mail do tutor", "Domiciliar", "Endereço")).append("\r\n");
        for (AppointmentModel a : atendimentos) {
            csv.append(String.join(";",
                    celula(a.getDataHora().format(DATA_CSV)),
                    celula(a.getDataHora().format(HORA_CSV)),
                    celula(ROTULO_STATUS.getOrDefault(a.getStatus(), String.valueOf(a.getStatus()))),
                    celula(a.getServico()),
                    celula(a.getPet() != null ? a.getPet().getNome() : null),
                    celula(a.getPet() != null ? a.getPet().getEspecie() : null),
                    celula(a.getTutor() != null ? a.getTutor().getNome() : null),
                    celula(a.getTutor() != null ? a.getTutor().getEmail() : null),
                    celula(Boolean.TRUE.equals(a.getAtendimentoDomiciliar()) ? "Sim" : "Não"),
                    celula(a.getEnderecoAtendimento()))).append("\r\n");
        }
        return csv.toString();
    }

    /**
     * Escapa a célula: aspas quando há separador, aspas ou quebra de linha, e um apóstrofo na frente
     * de valores que começam com = + - @ (o Excel os interpretaria como fórmula).
     */
    static String celula(String valor) {
        if (valor == null || valor.isEmpty()) return "";
        String texto = valor;
        char primeiro = texto.charAt(0);
        if (primeiro == '=' || primeiro == '+' || primeiro == '-' || primeiro == '@' || primeiro == '\t' || primeiro == '\r') {
            texto = "'" + texto;
        }
        if (texto.contains(";") || texto.contains("\"") || texto.contains("\n") || texto.contains("\r")) {
            texto = "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return texto;
    }
}
