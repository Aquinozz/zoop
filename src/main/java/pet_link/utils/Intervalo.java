package pet_link.utils;

import java.time.LocalDateTime;
import java.util.stream.Stream;

/** Período ocupado na agenda, do início (inclusive) ao fim (exclusive). */
public record Intervalo(LocalDateTime inicio, LocalDateTime fim) {

    /**
     * Inícios dos blocos de 30 minutos que o período cobre (10:00 a 11:00 vira 10:00 e 10:30). É o formato da lista de
     * horários ocupados: a tela marca como ocupado o horário que cruza algum bloco.
     */
    public Stream<LocalDateTime> blocos() {
        return Stream.iterate(inicio, bloco -> bloco.isBefore(fim), bloco -> bloco.plusMinutes(30));
    }
}
