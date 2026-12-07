package br.com.leaosomogyi.lkd.injecaodependencia.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Liga o {@link PricingPoliciesRegistrar} ao contexto. A configuração em si não declara nenhum
 * {@code @Bean}: o registrar faz o trabalho.
 */
@Configuration(proxyBeanMethods = false)
@Import(PricingPoliciesRegistrar.class)
public class PricingConfig {
}
