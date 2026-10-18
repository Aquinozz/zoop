package pet_link.utils;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Conta tentativas por chave (IP, e-mail...) numa janela fixa de tempo. Fica em memória, então vale
 * por instância do backend e zera a cada deploy, o que basta para frear força bruta no login.
 */
public class LimiteDeTentativas {

    /** Acima disso as janelas vencidas são descartadas, para o mapa não crescer sem fim. */
    private static final int LIMPAR_ACIMA_DE = 10_000;

    private final int maximo;
    private final Duration janela;
    private final Supplier<Instant> relogio;
    private final Map<String, Janela> janelas = new ConcurrentHashMap<>();

    private record Janela(Instant inicio, int tentativas) {
    }

    public LimiteDeTentativas(int maximo, Duration janela) {
        this(maximo, janela, Instant::now);
    }

    LimiteDeTentativas(int maximo, Duration janela, Supplier<Instant> relogio) {
        this.maximo = maximo;
        this.janela = janela;
        this.relogio = relogio;
    }

    /** Registra uma tentativa e diz se ela ainda cabe no limite da janela atual. */
    public boolean tentar(String chave) {
        return registrar(chave) <= maximo;
    }

    /** A chave já usou todas as tentativas da janela atual? Não conta uma tentativa nova. */
    public boolean esgotado(String chave) {
        Janela atual = janelas.get(chave);
        return atual != null && !venceu(atual, relogio.get()) && atual.tentativas() >= maximo;
    }

    /** Conta uma tentativa (por exemplo, uma senha errada) e devolve quantas a chave tem na janela. */
    public int registrar(String chave) {
        Instant agora = relogio.get();
        if (janelas.size() > LIMPAR_ACIMA_DE) janelas.values().removeIf(item -> venceu(item, agora));
        return janelas.compute(chave, (k, atual) -> atual == null || venceu(atual, agora)
                ? new Janela(agora, 1)
                : new Janela(atual.inicio(), atual.tentativas() + 1)).tentativas();
    }

    /** Esquece as tentativas da chave (por exemplo, depois de um login certo). */
    public void limpar(String chave) {
        janelas.remove(chave);
    }

    private boolean venceu(Janela item, Instant agora) {
        return !agora.isBefore(item.inicio().plus(janela));
    }
}
