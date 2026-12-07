package br.com.leaosomogyi.lkd.injecaodependencia.lifetime;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * Peça 1: sonda <b>prototype</b> (o "transient" do .NET): uma instância nova a cada vez que o
 * container é consultado.
 * <p>
 * <b>A pegadinha (dependência cativa):</b> "a cada vez que o container é consultado" não é "a cada
 * requisição". Injetada por construtor num singleton (o {@code DiController}, o {@code LifetimeService}),
 * ela é criada UMA vez, na criação do singleton, e fica presa nele para sempre. O Spring não avisa.
 * Para "uma nova a cada uso", peça ao container na hora: {@code ObjectProvider<TransientProbe>}
 * (ou um método {@code @Lookup}).
 * <p>
 * Equivalente .NET: {@code AddTransient<TransientProbe>()}. Lá o controller é criado por requisição,
 * então o transient injetado nele muda a cada requisição.
 */
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class TransientProbe {

    private static final AtomicLong CREATED = new AtomicLong();

    private final String id;

    public TransientProbe() {
        this.id = ProbeIds.newId();
        CREATED.incrementAndGet();
    }

    public String id() {
        return id;
    }

    public static long created() {
        return CREATED.get();
    }
}
