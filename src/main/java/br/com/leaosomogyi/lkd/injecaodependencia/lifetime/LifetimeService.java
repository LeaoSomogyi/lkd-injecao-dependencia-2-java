package br.com.leaosomogyi.lkd.injecaodependencia.lifetime;

import org.springframework.stereotype.Service;

/**
 * Peça 1: segundo consumidor das três sondas, para comparar com o que o controller recebeu.
 * <p>
 * Lifetime: <b>singleton</b> (o padrão do Spring, sem anotação de escopo). No repo .NET o equivalente é
 * {@code AddScoped} (convenção da série para services). Essa diferença é parte do post: no Spring, quase
 * tudo é singleton, e o que é "por requisição" chega por proxy.
 */
@Service
public class LifetimeService {

    private final SingletonProbe singletonProbe;
    private final ScopedProbe scopedProbe;
    private final TransientProbe transientProbe;

    public LifetimeService(SingletonProbe singletonProbe, ScopedProbe scopedProbe, TransientProbe transientProbe) {
        this.singletonProbe = singletonProbe;
        this.scopedProbe = scopedProbe;     // proxy: resolve a instância da requisição a cada chamada
        this.transientProbe = transientProbe; // cativa: criada uma vez, junto com este singleton
    }

    public String singletonId() {
        return singletonProbe.id();
    }

    public String scopedId() {
        return scopedProbe.id();
    }

    public String transientId() {
        return transientProbe.id();
    }
}
