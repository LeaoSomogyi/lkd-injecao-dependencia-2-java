package br.com.leaosomogyi.lkd.injecaodependencia.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import br.com.leaosomogyi.lkd.injecaodependencia.repository.CountingProductRepository;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.ProductRepository;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.RepositoryMetrics;

/**
 * Peça 4: o <b>decorator</b> de forma declarativa.
 * <p>
 * Existem dois beans do tipo {@link ProductRepository}: {@code mongoProductRepository} (o de verdade) e
 * {@code countingProductRepository} (o decorator). Sem desempate, quem injeta {@code ProductRepository}
 * quebraria o startup com {@code NoUniqueBeanDefinitionException}. O desempate:
 * <ul>
 *   <li>{@code @Primary}: o decorator ganha para todo mundo que pede {@code ProductRepository} sem qualificador;</li>
 *   <li>{@code @Qualifier("mongoProductRepository")}: só o decorator recebe o repository de verdade.</li>
 * </ul>
 * Equivalente .NET: {@code AddScoped<IProductRepository>(sp => new CountingProductRepository(
 * sp.GetRequiredService<MongoProductRepository>(), sp.GetRequiredService<RepositoryMetrics>()))}. Lá o
 * desempate implícito é "o último registro vence".
 */
@Configuration(proxyBeanMethods = false)
public class RepositoryConfig {

    @Bean
    @Primary
    public ProductRepository countingProductRepository(@Qualifier("mongoProductRepository") ProductRepository inner,
                                                       RepositoryMetrics metrics) {
        return new CountingProductRepository(inner, metrics);
    }
}
