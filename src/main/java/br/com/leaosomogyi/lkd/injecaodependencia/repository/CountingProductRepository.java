package br.com.leaosomogyi.lkd.injecaodependencia.repository;

import java.util.List;
import java.util.Optional;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;

/**
 * Peça 4: <b>decorator</b> de {@link ProductRepository}. Conta a chamada em {@link RepositoryMetrics} e
 * delega para o repository "de verdade" ({@code inner}).
 * <p>
 * Repare que esta classe NÃO tem {@code @Component}: quem a registra é o {@code @Bean @Primary} de
 * {@link br.com.leaosomogyi.lkd.injecaodependencia.config.RepositoryConfig}, que escolhe o {@code inner}
 * por nome ({@code @Qualifier("mongoProductRepository")}).
 * <p>
 * Equivalente .NET: {@code services.AddScoped<IProductRepository>(sp => new CountingProductRepository(...))},
 * uma factory escrita à mão (o container padrão do .NET não tem decorator; o Scrutor tem).
 */
public class CountingProductRepository implements ProductRepository {

    private final ProductRepository inner;
    private final RepositoryMetrics metrics;

    public CountingProductRepository(ProductRepository inner, RepositoryMetrics metrics) {
        this.inner = inner;
        this.metrics = metrics;
    }

    /** O repository decorado (usado pelo /api/di/decorator para montar a cadeia). */
    public ProductRepository inner() {
        return inner;
    }

    @Override
    public List<Product> findAll() {
        metrics.increment(RepositoryMetrics.FIND_ALL);
        return inner.findAll();
    }

    @Override
    public Optional<Product> findById(String id) {
        metrics.increment(RepositoryMetrics.FIND_BY_ID);
        return inner.findById(id);
    }

    @Override
    public Product insert(Product product) {
        metrics.increment(RepositoryMetrics.INSERT);
        return inner.insert(product);
    }

    @Override
    public boolean update(Product product) {
        metrics.increment(RepositoryMetrics.UPDATE);
        return inner.update(product);
    }

    @Override
    public boolean deleteById(String id) {
        metrics.increment(RepositoryMetrics.DELETE_BY_ID);
        return inner.deleteById(id);
    }
}
