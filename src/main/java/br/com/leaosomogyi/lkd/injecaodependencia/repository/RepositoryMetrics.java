package br.com.leaosomogyi.lkd.injecaodependencia.repository;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

/**
 * Peça 4: contadores de chamadas ao repository, um por operação. Singleton (o padrão do Spring),
 * compartilhado por todas as requisições, por isso {@link AtomicLong}.
 * <p>
 * Equivalente .NET: {@code AddSingleton<RepositoryMetrics>()} com {@code Interlocked.Increment}.
 */
@Component
public class RepositoryMetrics {

    public static final String FIND_ALL = "findAll";
    public static final String FIND_BY_ID = "findById";
    public static final String INSERT = "insert";
    public static final String UPDATE = "update";
    public static final String DELETE_BY_ID = "deleteById";

    /** Ordem fixa das chaves no JSON do /api/di/decorator (todas aparecem, mesmo com 0). */
    public static final List<String> OPERATIONS = List.of(FIND_ALL, FIND_BY_ID, INSERT, UPDATE, DELETE_BY_ID);

    private final Map<String, AtomicLong> counters;

    public RepositoryMetrics() {
        Map<String, AtomicLong> map = new LinkedHashMap<>();
        for (String operation : OPERATIONS) {
            map.put(operation, new AtomicLong());
        }
        this.counters = Collections.unmodifiableMap(map);
    }

    public void increment(String operation) {
        AtomicLong counter = counters.get(operation);
        if (counter == null) {
            throw new IllegalArgumentException("Unknown repository operation: " + operation);
        }
        counter.incrementAndGet();
    }

    /** Cópia dos valores atuais, na ordem de {@link #OPERATIONS}. */
    public Map<String, Long> snapshot() {
        Map<String, Long> copy = new LinkedHashMap<>();
        counters.forEach((operation, counter) -> copy.put(operation, counter.get()));
        return copy;
    }
}
