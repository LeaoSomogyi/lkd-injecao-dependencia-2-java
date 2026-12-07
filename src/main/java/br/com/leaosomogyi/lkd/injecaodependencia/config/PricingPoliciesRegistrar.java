package br.com.leaosomogyi.lkd.injecaodependencia.config;

import org.springframework.beans.factory.BeanRegistrar;
import org.springframework.beans.factory.BeanRegistry;
import org.springframework.core.env.Environment;

import br.com.leaosomogyi.lkd.injecaodependencia.pricing.ClearancePricingPolicy;
import br.com.leaosomogyi.lkd.injecaodependencia.pricing.RegularPricingPolicy;

/**
 * Peças 3 e 5: registro <b>programático</b> de beans com o {@link BeanRegistrar}, novo no Spring
 * Framework 7.
 * <p>
 * É código Java comum (dá para usar {@code if}, laço, {@code env.matchesProfiles(...)}), executado na
 * fase de registro das definições, ou seja, antes de qualquer bean ser criado. O nome do bean
 * ({@code "regular"}, {@code "clearance"}) é a chave da política. Importado por
 * {@code @Import(PricingPoliciesRegistrar.class)} em {@link PricingConfig}.
 * <p>
 * Equivalente .NET: o extension method {@code AddPricingPolicies(this IServiceCollection ...)} com
 * {@code AddKeyedSingleton<IPricingPolicy, RegularPricingPolicy>("regular")}.
 * <p>
 * A {@code black-friday} fica de fora de propósito: ela é condicional e mora em
 * {@link br.com.leaosomogyi.lkd.injecaodependencia.pricing.BlackFridayPricingPolicy}
 * ({@code @Component} + {@code @ConditionalOnProperty}).
 */
public class PricingPoliciesRegistrar implements BeanRegistrar {

    @Override
    public void register(BeanRegistry registry, Environment env) {
        registry.registerBean("regular", RegularPricingPolicy.class);
        registry.registerBean("clearance", ClearancePricingPolicy.class);
    }
}
