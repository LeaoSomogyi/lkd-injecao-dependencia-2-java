package br.com.leaosomogyi.lkd.injecaodependencia.repository;

import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Repository;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;

/**
 * O repository "de verdade" (MongoDB). Delegação simples para o {@link SpringDataProductRepository}.
 * <p>
 * Tem nome explícito ({@code "mongoProductRepository"}) porque é por esse nome que o decorator o pede
 * ({@code @Qualifier("mongoProductRepository")} em
 * {@link br.com.leaosomogyi.lkd.injecaodependencia.config.RepositoryConfig}). Quem injeta
 * {@link ProductRepository} sem qualificador recebe o decorator ({@code @Primary}), não esta classe.
 */
@Repository("mongoProductRepository")
public class MongoProductRepository implements ProductRepository {

    private final SpringDataProductRepository springData;

    public MongoProductRepository(SpringDataProductRepository springData) {
        this.springData = springData;
    }

    @Override
    public List<Product> findAll() {
        return springData.findAll();
    }

    @Override
    public Optional<Product> findById(String id) {
        if (!ObjectId.isValid(id)) {
            return Optional.empty();
        }
        return springData.findById(id);
    }

    @Override
    public Product insert(Product product) {
        return springData.insert(product);
    }

    @Override
    public boolean update(Product product) {
        if (product.getId() == null || !ObjectId.isValid(product.getId()) || !springData.existsById(product.getId())) {
            return false;
        }
        springData.save(product);
        return true;
    }

    @Override
    public boolean deleteById(String id) {
        if (!ObjectId.isValid(id) || !springData.existsById(id)) {
            return false;
        }
        springData.deleteById(id);
        return true;
    }
}
