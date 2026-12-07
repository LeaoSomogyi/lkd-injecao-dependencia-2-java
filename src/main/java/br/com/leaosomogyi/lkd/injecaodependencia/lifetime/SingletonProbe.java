package br.com.leaosomogyi.lkd.injecaodependencia.lifetime;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

/**
 * Peça 1: sonda <b>singleton</b>. Nenhuma anotação de escopo: no Spring, singleton é o padrão.
 * <p>
 * Equivalente .NET: {@code AddSingleton<SingletonProbe>()}.
 */
@Component
public class SingletonProbe {

    private static final AtomicLong CREATED = new AtomicLong();

    private final String id;

    public SingletonProbe() {
        this.id = ProbeIds.newId();
        CREATED.incrementAndGet();
    }

    public String id() {
        return id;
    }

    /** Quantas instâncias já foram criadas (contador estático, vale para a JVM inteira). */
    public static long created() {
        return CREATED.get();
    }
}
