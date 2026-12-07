package br.com.leaosomogyi.lkd.injecaodependencia.repository;

import java.util.List;
import java.util.Optional;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;

/**
 * Repository do catálogo como <b>interface do domínio</b> (mesmas operações do {@code IProductRepository}
 * do repo .NET).
 * <p>
 * Mudança em relação ao post #1: aqui ela NÃO estende {@code MongoRepository}. Motivo: para decorar
 * um repository (peça 4) eu preciso de uma interface pequena e minha. Decorar uma interface do Spring
 * Data obrigaria o decorator a implementar dezenas de métodos ({@code CrudRepository},
 * {@code PagingAndSortingRepository}, {@code QueryByExampleExecutor}...). A interface gerada pelo Spring
 * Data continua existindo ({@link SpringDataProductRepository}), mas como detalhe de implementação do
 * {@link MongoProductRepository}.
 * <p>
 * Id que não é ObjectId é tratado como inexistente (vazio / {@code false}), sem exceção.
 */
public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(String id);

    Product insert(Product product);

    /** @return {@code false} se o produto não existe. */
    boolean update(Product product);

    /** @return {@code false} se o produto não existe. */
    boolean deleteById(String id);
}
