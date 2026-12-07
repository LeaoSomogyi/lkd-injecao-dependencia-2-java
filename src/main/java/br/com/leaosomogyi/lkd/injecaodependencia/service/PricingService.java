package br.com.leaosomogyi.lkd.injecaodependencia.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.PriceQuoteResponse;
import br.com.leaosomogyi.lkd.injecaodependencia.pricing.PricingPolicy;
import br.com.leaosomogyi.lkd.injecaodependencia.pricing.UnknownPricingPolicyException;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.ProductRepository;

/**
 * Peça 3: escolhe uma entre várias implementações de {@link PricingPolicy} pela chave.
 * <ul>
 *   <li>{@code Map<String, PricingPolicy>}: o Spring injeta TODOS os beans do tipo, indexados pelo
 *       <b>nome do bean</b>. Como o nome é a chave, o "dicionário de estratégias" vem pronto.</li>
 *   <li>{@code @Qualifier("regular")}: a política padrão, escolhida pelo nome.</li>
 * </ul>
 * Se a {@code black-friday} estiver desligada (peça 6), ela só não aparece no mapa: nada aqui muda.
 * <p>
 * Lifetime: singleton (padrão do Spring). No .NET o equivalente é scoped, com
 * {@code [FromKeyedServices("regular")]} e {@code GetKeyedService<IPricingPolicy>(key)}.
 */
@Service
public class PricingService {

    public static final String DEFAULT_POLICY = "regular";

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final Map<String, PricingPolicy> policies;
    private final PricingPolicy defaultPolicy;
    private final ProductRepository repository;

    public PricingService(Map<String, PricingPolicy> policies,
                          @Qualifier(DEFAULT_POLICY) PricingPolicy defaultPolicy,
                          ProductRepository repository) {
        // TreeMap: chaves em ordem alfabética para a mensagem de erro (mesma ordem ordinal do .NET).
        this.policies = new TreeMap<>(policies);
        this.defaultPolicy = defaultPolicy;
        this.repository = repository;
    }

    /** Chaves registradas no container, em ordem alfabética. */
    public List<String> availablePolicies() {
        return List.copyOf(policies.keySet());
    }

    public PriceQuoteResponse quote(String productId, String policyKey) {
        // 1) valida a política ANTES de buscar o produto
        boolean useDefault = policyKey == null || policyKey.isBlank();
        String key = useDefault ? DEFAULT_POLICY : policyKey;
        PricingPolicy policy = useDefault ? defaultPolicy : policies.get(key);
        if (policy == null) {
            throw new UnknownPricingPolicyException(key, availablePolicies());
        }

        // 2) busca o produto (passa pelo decorator)
        Product product = repository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        BigDecimal basePrice = product.getPrice();
        int discount = policy.discountPercent();
        return new PriceQuoteResponse(product.getId(), key, basePrice, discount, finalPrice(basePrice, discount));
    }

    /** round(base * (100 - desconto) / 100, 2) com HALF_UP (no .NET: MidpointRounding.AwayFromZero). */
    static BigDecimal finalPrice(BigDecimal basePrice, int discountPercent) {
        return basePrice.multiply(BigDecimal.valueOf(100L - discountPercent))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }
}
