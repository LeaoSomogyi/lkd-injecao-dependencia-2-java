package br.com.leaosomogyi.lkd.injecaodependencia.pricing;

/**
 * Preço cheio. Sem {@code @Component}: registrada como bean {@code "regular"} pelo
 * {@link br.com.leaosomogyi.lkd.injecaodependencia.config.PricingPoliciesRegistrar} ({@code BeanRegistrar}).
 */
public class RegularPricingPolicy implements PricingPolicy {

    @Override
    public int discountPercent() {
        return 0;
    }
}
