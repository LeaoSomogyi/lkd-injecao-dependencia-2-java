package br.com.leaosomogyi.lkd.injecaodependencia.config;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Bônus da peça 6: {@code @ConditionalOnMissingBean}, o "registre só se ninguém registrou antes".
 * <p>
 * É o padrão que as auto-configurations do Boot usam em todo lugar: o framework oferece um default e
 * recua se a aplicação (ou um teste) declarar o seu. O {@code ProductService} usa este relógio no
 * {@code createdAt}; os testes registram um {@code Clock.fixed(...)} que ganha do padrão.
 * <p>
 * Cuidado: fora de auto-configuration, o resultado depende da ORDEM em que as definições são
 * registradas (a condição só enxerga o que já foi registrado). Aqui funciona porque ninguém mais na
 * aplicação declara um {@code Clock}; o teste registra o dele antes.
 * <p>
 * Equivalente .NET: {@code services.TryAddSingleton(TimeProvider.System)}.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    @Bean
    @ConditionalOnMissingBean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
