package pet_link.utils;

import lombok.experimental.UtilityClass;
import pet_link.exceptions.BadRequestException;
import pet_link.models.HorarioDia;
import pet_link.models.HorarioServico;
import pet_link.models.PrecoServico;
import pet_link.models.PrestadorModel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Regras da agenda semanal e das datas bloqueadas do profissional. */
@UtilityClass
public class Disponibilidade {

    public static final int MAX_DIAS_BLOQUEADOS = 60;
    public static final int MAX_PERIODOS_POR_DIA = 2;
    private static final String[] DIAS = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};

    private static final Comparator<HorarioDia> ORDEM = Comparator.comparing(HorarioDia::getDia).thenComparing(HorarioDia::getAbre);

    /**
     * Até dois períodos por dia (para o intervalo de almoço), cada um com abertura antes do fechamento
     * e sem se sobreporem; devolve a semana em ordem.
     */
    public static List<HorarioDia> validar(List<HorarioDia> horarios) {
        for (HorarioDia horario : horarios) {
            if (horario.getDia() == null || horario.getAbre() == null || horario.getFecha() == null) {
                throw new BadRequestException("Informe o dia e os horários de abertura e fechamento.");
            }
            if (!horario.getAbre().isBefore(horario.getFecha())) {
                throw new BadRequestException("O horário de abertura deve ser antes do fechamento.");
            }
        }
        List<HorarioDia> semana = horarios.stream().sorted(ORDEM).toList();
        for (int i = 1; i < semana.size(); i++) {
            HorarioDia anterior = semana.get(i - 1), atual = semana.get(i);
            if (anterior.getDia() != atual.getDia()) continue;
            if (i >= 2 && semana.get(i - 2).getDia() == atual.getDia()) {
                throw new BadRequestException("Informe no máximo " + MAX_PERIODOS_POR_DIA + " períodos por dia da semana.");
            }
            if (atual.getAbre().isBefore(anterior.getFecha())) {
                throw new BadRequestException("Os períodos do mesmo dia não podem se sobrepor.");
            }
        }
        return semana;
    }

    /** Só datas de hoje em diante, sem repetição e até o limite. */
    public static Set<LocalDate> validarBloqueios(Collection<LocalDate> datas) {
        Set<LocalDate> futuras = new TreeSet<>();
        for (LocalDate data : datas) {
            if (data != null && !data.isBefore(LocalDate.now())) futuras.add(data);
        }
        if (futuras.size() > MAX_DIAS_BLOQUEADOS) {
            throw new BadRequestException("É possível bloquear até " + MAX_DIAS_BLOQUEADOS + " datas.");
        }
        return futuras;
    }

    /**
     * Texto de exibição, juntando dias seguidos com o mesmo horário:
     * "Seg a Sex: 08h às 12h e 14h às 18h | Sáb: 08h às 13h".
     */
    public static String texto(List<HorarioDia> horarios) {
        // Horário de cada dia já como texto, na ordem da semana.
        Map<DayOfWeek, String> porDia = new java.util.EnumMap<>(DayOfWeek.class);
        horarios.stream().sorted(ORDEM).forEach(horario ->
                porDia.merge(horario.getDia(), hora(horario.getAbre()) + " às " + hora(horario.getFecha()), (a, b) -> a + " e " + b));

        List<DayOfWeek> dias = new ArrayList<>(porDia.keySet());
        List<String> grupos = new ArrayList<>();
        int inicio = 0;
        for (int i = 1; i <= dias.size(); i++) {
            boolean continua = i < dias.size()
                    && dias.get(i).getValue() == dias.get(i - 1).getValue() + 1
                    && porDia.get(dias.get(i)).equals(porDia.get(dias.get(inicio)));
            if (continua) continue;
            String nomes = DIAS[dias.get(inicio).getValue() - 1];
            if (i - 1 > inicio) nomes += " a " + DIAS[dias.get(i - 1).getValue() - 1];
            grupos.add(nomes + ": " + porDia.get(dias.get(inicio)));
            inicio = i;
        }
        return String.join(" | ", grupos);
    }

    /** Serviços do profissional, como ele escreveu ("Consulta, Banho e Tosa" vira [Consulta, Banho e Tosa]). */
    public static List<String> servicos(PrestadorModel prestador) {
        if (prestador.getServicos() == null) return List.of();
        return Arrays.stream(prestador.getServicos().split(",")).map(String::trim).filter(servico -> !servico.isEmpty()).toList();
    }

    /** O serviço na grafia do profissional (sem diferenciar maiúsculas e espaços); vazio se ele não oferece. */
    public static Optional<String> servicoOferecido(PrestadorModel prestador, String servico) {
        if (servico == null || servico.isBlank()) return Optional.empty();
        return servicos(prestador).stream().filter(nome -> nome.equalsIgnoreCase(servico.trim())).findFirst();
    }

    /** Semana do serviço: a dele, se o profissional cadastrou um horário próprio; senão, a semana de atendimento. */
    public static List<HorarioDia> horariosDoServico(PrestadorModel prestador, String servico) {
        if (servico != null && !servico.isBlank()) {
            List<HorarioDia> proprios = prestador.getHorariosPorServico().stream()
                    .filter(horario -> horario.getServico().equalsIgnoreCase(servico.trim()))
                    .map(HorarioServico::periodo)
                    .toList();
            if (!proprios.isEmpty()) return proprios;
        }
        return prestador.getHorarios();
    }

    /**
     * Horário próprio de cada serviço, com as mesmas regras da semana (até dois períodos por dia, sem sobreposição).
     * O nome fica na grafia da lista de serviços; serviço fora da lista é recusado.
     */
    public static List<HorarioServico> validarPorServico(List<HorarioServico> horarios, List<String> servicos) {
        Map<String, List<HorarioDia>> porServico = new LinkedHashMap<>();
        for (HorarioServico horario : horarios) {
            if (horario.getServico() == null || horario.getServico().isBlank()) {
                throw new BadRequestException("Informe o serviço de cada horário.");
            }
            String nome = servicos.stream().filter(servico -> servico.equalsIgnoreCase(horario.getServico().trim())).findFirst()
                    .orElseThrow(() -> new BadRequestException("\"" + horario.getServico().trim() + "\" não está entre os serviços oferecidos."));
            porServico.computeIfAbsent(nome, chave -> new ArrayList<>()).add(horario.periodo());
        }
        List<HorarioServico> validados = new ArrayList<>();
        porServico.forEach((servico, semana) -> {
            try {
                validar(semana).forEach(horario -> validados.add(new HorarioServico(servico, horario.getDia(), horario.getAbre(), horario.getFecha())));
            } catch (BadRequestException e) {
                throw new BadRequestException(servico + ": " + e.getMessage());
            }
        });
        return validados;
    }

    private static final BigDecimal PRECO_MAXIMO = new BigDecimal("99999.99");

    /**
     * Preço de cada serviço, em reais com centavos: maior que zero, até R$ 99.999,99 e um por serviço. O nome fica na
     * grafia da lista de serviços; serviço fora da lista é recusado.
     */
    public static List<PrecoServico> validarPrecos(List<PrecoServico> precos, List<String> servicos) {
        Map<String, PrecoServico> porServico = new LinkedHashMap<>();
        for (PrecoServico preco : precos) {
            if (preco.getServico() == null || preco.getServico().isBlank() || preco.getPreco() == null) {
                throw new BadRequestException("Informe o serviço e o preço.");
            }
            String nome = servicos.stream().filter(servico -> servico.equalsIgnoreCase(preco.getServico().trim())).findFirst()
                    .orElseThrow(() -> new BadRequestException("\"" + preco.getServico().trim() + "\" não está entre os serviços oferecidos."));
            BigDecimal valor = preco.getPreco().setScale(2, RoundingMode.HALF_UP);
            if (valor.signum() <= 0 || valor.compareTo(PRECO_MAXIMO) > 0) {
                throw new BadRequestException(nome + ": o preço deve ser maior que zero e até R$ 99.999,99.");
            }
            if (porServico.put(nome.toLowerCase(), new PrecoServico(nome, valor, preco.isPorHora())) != null) {
                throw new BadRequestException(nome + ": informe um preço só.");
            }
        }
        return new ArrayList<>(porServico.values());
    }

    /** Menor preço da lista, para o "a partir de" das listagens; nulo sem preço. */
    public static BigDecimal precoMinimo(Collection<PrecoServico> precos) {
        return precos.stream().map(PrecoServico::getPreco).min(Comparator.naturalOrder()).orElse(null);
    }

    /**
     * Recusa o atendimento em data bloqueada ou fora do período do dia.
     * Profissional sem semana cadastrada aceita qualquer horário, como antes da agenda estruturada.
     */
    public static void exigirAtendimento(PrestadorModel prestador, LocalDateTime inicio, int duracaoMinutos) {
        exigirAtendimento(prestador, inicio, duracaoMinutos, null);
    }

    /** Igual, no horário do serviço: o próprio, se ele tiver, ou a semana de atendimento. */
    public static void exigirAtendimento(PrestadorModel prestador, LocalDateTime inicio, int duracaoMinutos, String servico) {
        if (prestador.getDiasBloqueados().contains(inicio.toLocalDate())) {
            throw new BadRequestException("O profissional não atende nesta data.");
        }
        List<HorarioDia> semana = horariosDoServico(prestador, servico);
        if (semana.isEmpty()) return;
        LocalDateTime fim = inicio.plusMinutes(duracaoMinutos);
        boolean cabe = fim.toLocalDate().equals(inicio.toLocalDate()) && semana.stream().anyMatch(horario ->
                horario.getDia() == inicio.getDayOfWeek()
                        && !inicio.toLocalTime().isBefore(horario.getAbre())
                        && !fim.toLocalTime().isAfter(horario.getFecha()));
        if (!cabe) {
            throw new BadRequestException(semana == prestador.getHorarios()
                    ? "O profissional não atende neste horário."
                    : "Este serviço não é atendido neste horário.");
        }
    }

    private static String hora(LocalTime hora) {
        return String.format(hora.getMinute() == 0 ? "%02dh" : "%02dh%02d", hora.getHour(), hora.getMinute());
    }
}
