package br.com.leaosomogyi.lkd.injecaodependencia.container;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import br.com.leaosomogyi.lkd.injecaodependencia.config.ClockConfig;
import br.com.leaosomogyi.lkd.injecaodependencia.config.PricingConfig;
import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.ProductRequest;
import br.com.leaosomogyi.lkd.injecaodependencia.pricing.BlackFridayPricingPolicy;
import br.com.leaosomogyi.lkd.injecaodependencia.pricing.PricingPolicy;
import br.com.leaosomogyi.lkd.injecaodependencia.pricing.UnknownPricingPolicyException;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.ProductRepository;
import br.com.leaosomogyi.lkd.injecaodependencia.service.PricingService;
import br.com.leaosomogyi.lkd.injecaodependencia.service.ProductService;

/**
 * Peça 6: registro condicional por configuração ({@code @ConditionalOnProperty}) e o bônus
 * {@code @ConditionalOnMissingBean}.
 * <p>
 * O {@link ApplicationContextRunner} monta um contexto pequeno e declarativo por teste: a propriedade
 * entra com {@code withPropertyValues(...)}, ANTES do registro dos beans. (No .NET, a pegadinha é que o
 * {@code if} roda no {@code Program.cs}, então o teste precisa de {@code UseSetting}.)
 */
class ConditionalRegistrationTest {

    private final ApplicationContextRunner pricing = new ApplicationContextRunner()
            .withBean(ProductRepository.class, () -> mock(ProductRepository.class))
            .withUserConfiguration(PricingConfig.class, BlackFridayPricingPolicy.class, PricingService.class);

    @Test
    void withoutThePropertyBlackFridayDoesNotExist() {
        pricing.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean("black-friday");
            assertThat(context.getBeansOfType(PricingPolicy.class)).containsOnlyKeys("clearance", "regular");
        });
    }

    @Test
    void withThePropertyFalseBlackFridayDoesNotExistAndTheRestKeepsWorking() {
        pricing.withPropertyValues("app.pricing.black-friday.enabled=false").run(context -> {
            assertThat(context).doesNotHaveBean("black-friday");

            // o Map<String, PricingPolicy> e o @Qualifier("regular") continuam funcionando
            PricingService service = context.getBean(PricingService.class);
            assertThat(service.availablePolicies()).containsExactly("clearance", "regular");
            assertThatThrownBy(() -> service.quote("665f1f77bcf86cd799439011", "black-friday"))
                    .isInstanceOf(UnknownPricingPolicyException.class)
                    .hasMessage("Pricing policy 'black-friday' does not exist. Available: clearance, regular.");
        });
    }

    @Test
    void anyValueOtherThanTrueAlsoDisables() {
        pricing.withPropertyValues("app.pricing.black-friday.enabled=yes")
                .run(context -> assertThat(context).doesNotHaveBean("black-friday"));
    }

    @Test
    void withThePropertyTrueBlackFridayExists() {
        pricing.withPropertyValues("app.pricing.black-friday.enabled=true").run(context -> {
            assertThat(context).hasBean("black-friday");
            assertThat(context.getBean("black-friday")).isInstanceOf(BlackFridayPricingPolicy.class);
            assertThat(context.getBean(PricingService.class).availablePolicies())
                    .containsExactly("black-friday", "clearance", "regular");
        });
    }

    @Test
    void beanRegistrarRegistersRegularAndClearanceByName() {
        pricing.run(context -> {
            assertThat(context.getBean("regular", PricingPolicy.class).discountPercent()).isZero();
            assertThat(context.getBean("clearance", PricingPolicy.class).discountPercent()).isEqualTo(50);
        });
    }

    // ------------------------------------------------------------------ Bônus: @ConditionalOnMissingBean

    @Test
    void defaultClockIsSystemUtc() {
        new ApplicationContextRunner()
                .withUserConfiguration(ClockConfig.class)
                .run(context -> assertThat(context.getBean(Clock.class)).isEqualTo(Clock.systemUTC()));
    }

    @Test
    void aClockRegisteredBeforeWinsOverTheDefault() {
        Instant fixedInstant = Instant.parse("2026-12-08T01:00:00.123456Z");
        Clock fixed = Clock.fixed(fixedInstant, ZoneOffset.UTC);
        ProductRepository repository = mock(ProductRepository.class);
        when(repository.insert(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setId("665f1f77bcf86cd799439011");
            return product;
        });

        new ApplicationContextRunner()
                .withBean("fixedClock", Clock.class, () -> fixed)
                .withBean(ProductRepository.class, () -> repository)
                .withUserConfiguration(ClockConfig.class, ProductService.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(Clock.class); // o default recuou
                    assertThat(context).hasBean("fixedClock");
                    assertThat(context).doesNotHaveBean("clock");

                    var created = context.getBean(ProductService.class)
                            .create(new ProductRequest("Teclado", "KB-001", new BigDecimal("199.90"), 10));
                    // relógio fixo + truncado em milissegundos
                    assertThat(created.createdAt()).isEqualTo(Instant.parse("2026-12-08T01:00:00.123Z"));
                });
    }
}
