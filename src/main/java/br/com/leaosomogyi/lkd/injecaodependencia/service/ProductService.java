package br.com.leaosomogyi.lkd.injecaodependencia.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.ProductMapper;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.ProductRequest;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.ProductResponse;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.ProductRepository;

/**
 * Regras de negócio do catálogo.
 * <p>
 * Recebe {@link ProductRepository} SEM qualificador: entre os dois beans desse tipo, ganha o
 * {@code @Primary}, ou seja, o decorator {@code CountingProductRepository}. Este service nem sabe que
 * existe um decorator.
 * <p>
 * O {@link Clock} vem do {@code @Bean @ConditionalOnMissingBean} de {@code ClockConfig} (ou do relógio fixo
 * de um teste).
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository repository;
    private final Clock clock;

    public ProductService(ProductRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public List<ProductResponse> findAll() {
        return repository.findAll().stream()
                .map(ProductMapper::toResponse)
                .toList();
    }

    public ProductResponse findById(String id) {
        return ProductMapper.toResponse(load(id));
    }

    public ProductResponse create(ProductRequest request) {
        // O BSON date guarda milissegundos; truncamos já aqui para a resposta do POST ser igual
        // ao que um GET (Java ou .NET) vai ler depois.
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MILLIS);
        Product saved = repository.insert(ProductMapper.toNewEntity(request, now));
        log.info("Product created id={} sku={}", saved.getId(), saved.getSku());
        return ProductMapper.toResponse(saved);
    }

    public ProductResponse update(String id, ProductRequest request) {
        Product product = load(id);
        ProductMapper.copyInto(request, product);
        if (!repository.update(product)) {
            throw new ProductNotFoundException(id);
        }
        log.info("Product updated id={}", id);
        return ProductMapper.toResponse(product);
    }

    public void delete(String id) {
        if (!repository.deleteById(id)) {
            throw new ProductNotFoundException(id);
        }
        log.info("Product deleted id={}", id);
    }

    private Product load(String id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
}
