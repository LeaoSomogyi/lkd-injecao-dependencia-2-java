package br.com.leaosomogyi.lkd.injecaodependencia.pricing;

/**
 * Peça 3: várias implementações da mesma interface. Cada política é um bean singleton cujo
 * <b>nome</b> é a chave usada em {@code ?policy=} ({@code regular}, {@code black-friday}, {@code clearance}).
 * <p>
 * Equivalente .NET: {@code IPricingPolicy} registrada com keyed services
 * ({@code AddKeyedSingleton<IPricingPolicy, ...>("regular")}).
 */
public interface PricingPolicy {

    /** Desconto em pontos percentuais (0 a 100). */
    int discountPercent();
}
