package br.com.leaosomogyi.lkd.injecaodependencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import br.com.leaosomogyi.lkd.injecaodependencia.domain.Product;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.ProductRepository;

/**
 * As 6 peças com o contexto inteiro (sem Mongo).
 */
class DependencyInjectionApiTest extends AbstractApplicationTest {

    private static final String UUID_REGEX =
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";

    /** Sem qualificador: recebe o decorator (@Primary), que delega para o fake em memória. */
    @Autowired
    private ProductRepository repository;

    private String newProduct(String price) {
        Product product = new Product("Teclado", "KB-001", new BigDecimal(price), 10, Instant.parse("2026-12-08T01:00:00.123Z"));
        return repository.insert(product).getId();
    }

    private String getJson(String path) throws Exception {
        return mvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    // ------------------------------------------------------------------ Peça 1: lifetimes

    @Test
    void lifetimesShowTheCaptiveTransientAndTheScopedProxy() throws Exception {
        String first = getJson("/api/di/lifetimes");
        String second = getJson("/api/di/lifetimes");

        assertThat(JsonPath.<String>read(first, "$.stack")).isEqualTo("spring-boot-4");

        // singleton: o mesmo no controller e no service, e o mesmo entre requisições
        assertThat(JsonPath.<Boolean>read(first, "$.singleton.same")).isTrue();
        assertThat(JsonPath.<String>read(first, "$.singleton.controller"))
                .isEqualTo(JsonPath.<String>read(second, "$.singleton.controller"));

        // request scope: o mesmo dentro da requisição (os dois seguram o MESMO proxy), muda entre requisições
        assertThat(JsonPath.<Boolean>read(first, "$.scoped.same")).isTrue();
        assertThat(JsonPath.<String>read(first, "$.scoped.controller"))
                .isNotEqualTo(JsonPath.<String>read(second, "$.scoped.controller"));

        // prototype em singleton: controller e service têm instâncias diferentes...
        assertThat(JsonPath.<Boolean>read(first, "$.transient.same")).isFalse();
        // ...mas NENHUMA muda entre requisições: é a dependência cativa (no .NET, muda)
        assertThat(JsonPath.<String>read(first, "$.transient.controller"))
                .isEqualTo(JsonPath.<String>read(second, "$.transient.controller"));
        assertThat(JsonPath.<String>read(first, "$.transient.service"))
                .isEqualTo(JsonPath.<String>read(second, "$.transient.service"));

        // ObjectProvider: um novo a cada getObject()
        assertThat(JsonPath.<Boolean>read(first, "$.transientFromProvider.same")).isFalse();
        assertThat(JsonPath.<String>read(first, "$.transientFromProvider.first"))
                .isNotEqualTo(JsonPath.<String>read(second, "$.transientFromProvider.first"));

        // created.transient cresce só 2 por requisição (as duas do provider)
        long transientBefore = JsonPath.<Number>read(first, "$.created.transient").longValue();
        long transientAfter = JsonPath.<Number>read(second, "$.created.transient").longValue();
        assertThat(transientAfter - transientBefore).isEqualTo(2);
    }

    @Test
    void lifetimesIdsAreEightLowercaseHexChars() throws Exception {
        mvc.perform(get("/api/di/lifetimes"))
                .andExpect(jsonPath("$.singleton.controller", matchesPattern("^[0-9a-f]{8}$")))
                .andExpect(jsonPath("$.scoped.controller", matchesPattern("^[0-9a-f]{8}$")))
                .andExpect(jsonPath("$.transient.controller", matchesPattern("^[0-9a-f]{8}$")))
                .andExpect(jsonPath("$.transientFromProvider.second", matchesPattern("^[0-9a-f]{8}$")))
                .andExpect(jsonPath("$.created.singleton").isNumber())
                .andExpect(jsonPath("$.created.scoped").isNumber());
    }

    // ------------------------------------------------------------------ Peça 2: RequestContext

    @Test
    void requestContextReceivesTheIncomingCorrelationId() throws Exception {
        mvc.perform(get("/api/di/lifetimes").header("X-Correlation-Id", "smoke-123"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "smoke-123"))
                .andExpect(jsonPath("$.requestId").value("smoke-123"));
    }

    @Test
    void requestContextGeneratesAUuidWhenTheHeaderIsMissingOrUnsafe() throws Exception {
        mvc.perform(get("/api/di/lifetimes"))
                .andExpect(header().string("X-Correlation-Id", matchesPattern(UUID_REGEX)))
                .andExpect(jsonPath("$.requestId", matchesPattern(UUID_REGEX)));

        mvc.perform(get("/api/di/lifetimes").header("X-Correlation-Id", "bad value\nwith newline"))
                .andExpect(header().string("X-Correlation-Id", matchesPattern(UUID_REGEX)));
    }

    @Test
    void problemDetailsGetTheCorrelationIdFromTheInjectedRequestContext() throws Exception {
        mvc.perform(get("/api/products/{id}", "000000000000000000000000").header("X-Correlation-Id", "pd-404"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Correlation-Id", "pd-404"))
                .andExpect(jsonPath("$.correlationId").value("pd-404"));
    }

    // ------------------------------------------------------------------ Peças 3 e 6: políticas de preço

    @Test
    void blackFridayGives30PercentWithHalfUpRounding() throws Exception {
        String id = newProduct("199.90");

        mvc.perform(get("/api/products/{id}/price", id).param("policy", "black-friday"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(id))
                .andExpect(jsonPath("$.policy").value("black-friday"))
                .andExpect(jsonPath("$.basePrice").value(199.9))
                .andExpect(jsonPath("$.discountPercent").value(30))
                .andExpect(jsonPath("$.finalPrice").value(139.93));
    }

    @Test
    void clearanceGives50Percent() throws Exception {
        String id = newProduct("199.90");

        mvc.perform(get("/api/products/{id}/price", id).param("policy", "clearance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountPercent").value(50))
                .andExpect(jsonPath("$.finalPrice").value(99.95));
    }

    @Test
    void missingOrEmptyPolicyFallsBackToTheQualifiedDefault() throws Exception {
        String id = newProduct("199.90");

        mvc.perform(get("/api/products/{id}/price", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policy").value("regular"))
                .andExpect(jsonPath("$.discountPercent").value(0))
                .andExpect(jsonPath("$.finalPrice").value(199.9));

        mvc.perform(get("/api/products/{id}/price", id).param("policy", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policy").value("regular"));
    }

    @Test
    void unknownPolicyIs400BeforeLookingUpTheProduct() throws Exception {
        // produto inexistente + política inexistente: a política é validada primeiro (400, não 404)
        mvc.perform(get("/api/products/{id}/price", "000000000000000000000000")
                        .param("policy", "natal")
                        .header("X-Correlation-Id", "pd-400"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://tools.ietf.org/html/rfc9110#section-15.5.1"))
                .andExpect(jsonPath("$.title").value("Unknown pricing policy"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value(
                        "Pricing policy 'natal' does not exist. Available: black-friday, clearance, regular."))
                .andExpect(jsonPath("$.instance").value("/api/products/000000000000000000000000/price"))
                .andExpect(jsonPath("$.correlationId").value("pd-400"))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void priceOfUnknownProductIs404() throws Exception {
        mvc.perform(get("/api/products/{id}/price", "000000000000000000000000").param("policy", "regular"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Product not found"));
    }

    // ------------------------------------------------------------------ Peça 4: decorator

    @Test
    void decoratorShowsTheRealChainAndCountsCalls() throws Exception {
        String id = newProduct("10.00");

        String before = getJson("/api/di/decorator");
        mvc.perform(get("/api/products/{id}", id)).andExpect(status().isOk());
        mvc.perform(get("/api/products")).andExpect(status().isOk());
        String after = getJson("/api/di/decorator");

        assertThat(JsonPath.<java.util.List<String>>read(after, "$.chain"))
                .containsExactly("CountingProductRepository", "InMemoryProductRepository");
        assertThat(delta(before, after, "findById")).isEqualTo(1);
        assertThat(delta(before, after, "findAll")).isEqualTo(1);
        assertThat(delta(before, after, "insert")).isZero();

        mvc.perform(get("/api/di/decorator"))
                .andExpect(jsonPath("$.calls.findAll").isNumber())
                .andExpect(jsonPath("$.calls.findById").isNumber())
                .andExpect(jsonPath("$.calls.insert").isNumber())
                .andExpect(jsonPath("$.calls.update").isNumber())
                .andExpect(jsonPath("$.calls.deleteById").isNumber());
    }

    private static long delta(String before, String after, String operation) {
        return JsonPath.<Number>read(after, "$.calls." + operation).longValue()
                - JsonPath.<Number>read(before, "$.calls." + operation).longValue();
    }

    // ------------------------------------------------------------------ Peça 5: registros

    @Test
    void registrationsListOnlyApplicationBeansWithNormalizedLifetimes() throws Exception {
        mvc.perform(get("/api/di/registrations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stack").value("spring-boot-4"))
                .andExpect(jsonPath("$.services[*].lifetime", hasItems("singleton", "scoped", "transient")))
                // black-friday: registrada por @Component + @ConditionalOnProperty
                .andExpect(jsonPath("$.services[?(@.name == 'black-friday')]", hasSize(1)))
                .andExpect(jsonPath("$.services[?(@.name == 'black-friday')].contract", contains("PricingPolicy")))
                .andExpect(jsonPath("$.services[?(@.name == 'black-friday')].implementation", contains("BlackFridayPricingPolicy")))
                // regular/clearance: registradas pelo BeanRegistrar
                .andExpect(jsonPath("$.services[?(@.name == 'regular')].implementation", contains("RegularPricingPolicy")))
                .andExpect(jsonPath("$.services[?(@.name == 'clearance')].implementation", contains("ClearancePricingPolicy")))
                // decorator (@Bean @Primary) e o inner (aqui, o fake)
                .andExpect(jsonPath("$.services[?(@.implementation == 'CountingProductRepository')]", hasSize(1)))
                .andExpect(jsonPath("$.services[?(@.implementation == 'CountingProductRepository')].contract", contains("ProductRepository")))
                // @RequestScope: aparece o alvo, com o nome sem "scopedTarget." e lifetime scoped
                .andExpect(jsonPath("$.services[?(@.implementation == 'ScopedProbe')]", hasSize(1)))
                .andExpect(jsonPath("$.services[?(@.implementation == 'ScopedProbe')].name", contains("scopedProbe")))
                .andExpect(jsonPath("$.services[?(@.implementation == 'ScopedProbe')].lifetime", contains("scoped")))
                .andExpect(jsonPath("$.services[?(@.implementation == 'RequestContext')].lifetime", contains("scoped")))
                .andExpect(jsonPath("$.services[?(@.implementation == 'TransientProbe')].lifetime", contains("transient")))
                // fora: controllers, configurações, a classe principal e o proxy do Spring Data
                .andExpect(jsonPath("$.services[*].implementation", hasItem("LifetimeService")))
                .andExpect(jsonPath("$.services[?(@.implementation == 'DiController')]", hasSize(0)))
                .andExpect(jsonPath("$.services[?(@.implementation == 'RepositoryConfig')]", hasSize(0)))
                .andExpect(jsonPath("$.services[?(@.implementation == 'LkdInjecaoDependenciaApplication')]", hasSize(0)))
                .andExpect(jsonPath("$.services[?(@.name == 'springDataProductRepository')]", hasSize(0)));
    }
}
