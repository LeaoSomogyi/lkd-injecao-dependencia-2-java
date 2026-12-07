package br.com.leaosomogyi.lkd.injecaodependencia.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.bson.types.ObjectId;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;

/**
 * Fake em memória que substitui o {@code mongoProductRepository} nos testes. Fica POR BAIXO do decorator:
 * a cadeia vira {@code ["CountingProductRepository", "InMemoryProductRepository"]} (igual ao repo .NET).
 */
public class InMemoryProductRepository implements ProductRepository {

    private final Map<String, Product> store = new ConcurrentHashMap<>();

    @Override
    public List<Product> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public Optional<Product> findById(String id) {
        if (id == null || !ObjectId.isValid(id)) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public Product insert(Product product) {
        product.setId(new ObjectId().toHexString());
        store.put(product.getId(), product);
        return product;
    }

    @Override
    public boolean update(Product product) {
        if (product.getId() == null || !store.containsKey(product.getId())) {
            return false;
        }
        store.put(product.getId(), product);
        return true;
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && store.remove(id) != null;
    }
}
