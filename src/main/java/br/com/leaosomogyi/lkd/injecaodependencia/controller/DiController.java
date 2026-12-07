package br.com.leaosomogyi.lkd.injecaodependencia.controller;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.leaosomogyi.lkd.injecaodependencia.context.RequestContext;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.DecoratorResponse;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.LifetimesResponse;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.LifetimesResponse.Comparison;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.LifetimesResponse.Created;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.LifetimesResponse.FromProvider;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.RegistrationsResponse;
import br.com.leaosomogyi.lkd.injecaodependencia.lifetime.LifetimeService;
import br.com.leaosomogyi.lkd.injecaodependencia.lifetime.ScopedProbe;
import br.com.leaosomogyi.lkd.injecaodependencia.lifetime.SingletonProbe;
import br.com.leaosomogyi.lkd.injecaodependencia.lifetime.TransientProbe;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.CountingProductRepository;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.ProductRepository;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.RepositoryMetrics;
import br.com.leaosomogyi.lkd.injecaodependencia.service.ContainerIntrospectionService;

/**
 * Endpoints didáticos que deixam o container VISÍVEL (peças 1, 2, 4 e 5).
 * <p>
 * Este controller é um <b>singleton</b> (como todo controller no Spring MVC), criado uma vez no startup.
 * Isso explica o {@code /api/di/lifetimes}:
 * <ul>
 *   <li>{@link ScopedProbe}: chega um proxy; cada chamada vai para a instância da requisição corrente;</li>
 *   <li>{@link TransientProbe}: prototype criado UMA vez, na injeção: <b>dependência cativa</b>;</li>
 *   <li>{@code ObjectProvider<TransientProbe>}: o jeito certo de pedir "um novo a cada vez".</li>
 * </ul>
 * Equivalente .NET: o controller é criado POR REQUISIÇÃO (pelo {@code DefaultControllerActivator}), então
 * lá o transient injetado muda a cada requisição; o "pedir na hora" é o {@code IServiceProvider}.
 */
@RestController
@RequestMapping("/api/di")
public class DiController {

    static final String STACK = "spring-boot-4";

    private final SingletonProbe singletonProbe;
    private final ScopedProbe scopedProbe;
    private final TransientProbe transientProbe;
    private final LifetimeService lifetimeService;
    private final ObjectProvider<TransientProbe> transientProvider;
    private final RequestContext requestContext;
    private final ProductRepository productRepository;
    private final RepositoryMetrics repositoryMetrics;
    private final ContainerIntrospectionService introspection;

    public DiController(SingletonProbe singletonProbe,
                        ScopedProbe scopedProbe,
                        TransientProbe transientProbe,
                        LifetimeService lifetimeService,
                        ObjectProvider<TransientProbe> transientProvider,
                        RequestContext requestContext,
                        ProductRepository productRepository,
                        RepositoryMetrics repositoryMetrics,
                        ContainerIntrospectionService introspection) {
        this.singletonProbe = singletonProbe;
        this.scopedProbe = scopedProbe;
        this.transientProbe = transientProbe;
        this.lifetimeService = lifetimeService;
        this.transientProvider = transientProvider;
        this.requestContext = requestContext;
        this.productRepository = productRepository;
        this.repositoryMetrics = repositoryMetrics;
        this.introspection = introspection;
    }

    /** Peças 1 e 2: o que cada lifetime entrega ao controller e ao service nesta requisição. */
    @GetMapping("/lifetimes")
    public LifetimesResponse lifetimes() {
        String first = transientProvider.getObject().id();
        String second = transientProvider.getObject().id();

        return new LifetimesResponse(
                STACK,
                requestContext.getCorrelationId(),
                Comparison.of(singletonProbe.id(), lifetimeService.singletonId()),
                Comparison.of(scopedProbe.id(), lifetimeService.scopedId()),
                Comparison.of(transientProbe.id(), lifetimeService.transientId()),
                FromProvider.of(first, second),
                new Created(SingletonProbe.created(), ScopedProbe.created(), TransientProbe.created()));
    }

    /** Peça 4: a cadeia real do decorator (a partir das instâncias injetadas) e os contadores. */
    @GetMapping("/decorator")
    public DecoratorResponse decorator() {
        List<String> chain = productRepository instanceof CountingProductRepository counting
                ? List.of(simpleName(counting), simpleName(counting.inner()))
                : List.of(simpleName(productRepository));
        return new DecoratorResponse(chain, repositoryMetrics.snapshot());
    }

    /** Peça 5: os registros da aplicação no container. */
    @GetMapping("/registrations")
    public RegistrationsResponse registrations() {
        return new RegistrationsResponse(STACK, introspection.applicationRegistrations());
    }

    /** {@code getUserClass} tira o sufixo {@code $$SpringCGLIB$$0} de proxies de classe. */
    private static String simpleName(Object instance) {
        return ClassUtils.getUserClass(instance).getSimpleName();
    }
}
