package br.com.leaosomogyi.lkd.injecaodependencia.pricing;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Black Friday: 30%. Peça 6: registro <b>condicional</b> por configuração.
 * <p>
 * O {@code @ConditionalOnProperty} é avaliado pelo Spring no refresh do contexto, ANTES de criar o bean
 * (na verdade, antes até de registrar a definição): com {@code app.pricing.black-friday.enabled}
 * diferente de {@code "true"} (ou ausente, já que não há {@code matchIfMissing}), o bean simplesmente
 * não existe. Não é um {@code if} dentro do bean: some do {@code Map<String, PricingPolicy>}, do
 * {@code /api/di/registrations} e da mensagem de erro do {@code /price}.
 * <p>
 * Este bean é registrado por component scan ({@code @Component("black-friday")}), enquanto
 * {@code regular} e {@code clearance} vêm do {@code BeanRegistrar}: os dois jeitos do Spring 7 lado a lado.
 * <p>
 * Equivalente .NET: um {@code if (configuration.GetValue("App:Pricing:BlackFriday:Enabled", false))}
 * dentro do {@code AddPricingPolicies}. O container do .NET não tem registro condicional declarativo.
 */
@Component("black-friday")
@ConditionalOnProperty(prefix = "app.pricing.black-friday", name = "enabled", havingValue = "true")
public class BlackFridayPricingPolicy implements PricingPolicy {

    @Override
    public int discountPercent() {
        return 30;
    }
}
