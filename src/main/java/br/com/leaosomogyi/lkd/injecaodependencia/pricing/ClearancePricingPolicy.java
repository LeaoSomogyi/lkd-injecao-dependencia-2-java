package br.com.leaosomogyi.lkd.injecaodependencia.pricing;

/**
 * Queima de estoque: 50%. Sem {@code @Component}: registrada como bean {@code "clearance"} pelo
 * {@link br.com.leaosomogyi.lkd.injecaodependencia.config.PricingPoliciesRegistrar} ({@code BeanRegistrar}).
 */
public class ClearancePricingPolicy implements PricingPolicy {

    @Override
    public int discountPercent() {
        return 50;
    }
}
