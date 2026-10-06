package pet_link.dtos;

import java.time.LocalDate;
import java.util.List;

/** Relatório consolidado dos atendimentos de um profissional em um período. */
public record RelatorioProfissionalDTO(
        Periodo periodo,
        Resumo resumo,
        List<StatusTotal> porStatus,
        List<ServicoTotal> porServico,
        List<PontoSerie> serie,
        List<ClienteTotal> topClientes,
        List<NotaTotal> distribuicaoNotas) {

    /** granularidade: "DIA" (até 31 dias) ou "MES". */
    public record Periodo(LocalDate de, LocalDate ate, String granularidade) {
    }

    public record Resumo(
            long total,
            long finalizados,
            long cancelados,
            long pendentes,
            double taxaConclusao,
            double taxaCancelamento,
            long domiciliares,
            long clientesAtendidos,
            long clientesNovos,
            long petsAtendidos,
            Double notaMedia,
            long totalAvaliacoes) {
    }

    public record StatusTotal(String status, long total) {
    }

    public record ServicoTotal(String servico, long total) {
    }

    /** rotulo: "dd/MM" quando a granularidade é DIA, "MM/yyyy" quando é MES. */
    public record PontoSerie(String rotulo, long total, long finalizados, long cancelados) {
    }

    public record ClienteTotal(String tutorNome, long total) {
    }

    public record NotaTotal(int nota, long total) {
    }
}
