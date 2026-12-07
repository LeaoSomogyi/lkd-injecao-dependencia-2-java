package br.com.leaosomogyi.lkd.injecaodependencia.lifetime;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/**
 * Peça 1: sonda com escopo de <b>requisição</b> (o "scoped" do .NET).
 * <p>
 * {@code @RequestScope} = {@code @Scope("request", proxyMode = TARGET_CLASS)}. Quem injeta esta classe
 * (inclusive singletons, como o {@code DiController}) recebe um <b>proxy CGLIB</b>, não a instância.
 * A cada chamada de método, o proxy procura a instância da requisição corrente (no
 * {@code RequestContextHolder}) e delega para ela. Por isso:
 * <ul>
 *   <li>a classe e os métodos NÃO podem ser {@code final} (o CGLIB cria uma subclasse);</li>
 *   <li>{@code getClass()} no proxy devolve {@code ScopedProbe$$SpringCGLIB$$0}
 *       (use {@code ClassUtils.getUserClass});</li>
 *   <li>chamar o proxy fora de uma requisição lança {@code ScopeNotActiveException}.</li>
 * </ul>
 * O proxy é criado via Objenesis, sem chamar o construtor, então o contador abaixo conta só as
 * instâncias "de verdade" (uma por requisição que usa a sonda).
 * <p>
 * Equivalente .NET: {@code AddScoped<ScopedProbe>()} (lá não há proxy: quem é scoped só pode ser
 * consumido por scoped/transient, e o {@code ValidateScopes} garante isso no startup).
 */
@Component
@RequestScope
public class ScopedProbe {

    private static final AtomicLong CREATED = new AtomicLong();

    private final String id;

    public ScopedProbe() {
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
