package br.com.leaosomogyi.lkd.injecaodependencia.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;

/**
 * Interface do Spring Data: a implementação é gerada em runtime (um proxy JDK).
 * <p>
 * É detalhe de implementação do {@link MongoProductRepository}; o resto da aplicação só conhece o
 * {@link ProductRepository} do domínio. Ela NÃO estende {@link ProductRepository} de propósito: senão
 * viraria mais um candidato para injeção por tipo e o {@code @Primary} do decorator teria um concorrente.
 * <p>
 * Ficaria bem como package-private; está pública só por conservadorismo com o scanner do Spring Data.
 * Ela não aparece no {@code /api/di/registrations}: o bean é um proxy JDK ({@code jdk.proxy...}), fora
 * do pacote da aplicação.
 */
public interface SpringDataProductRepository extends MongoRepository<Product, String> {
}
