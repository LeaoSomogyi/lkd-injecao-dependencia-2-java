package br.com.leaosomogyi.lkd.injecaodependencia.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.ClassUtils;
import org.springframework.web.context.WebApplicationContext;

import br.com.leaosomogyi.lkd.injecaodependencia.LkdInjecaoDependenciaApplication;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.RegistrationsResponse.Registration;

/**
 * Peça 5: introspecção do container. Lê as definições de beans do
 * {@link ConfigurableListableBeanFactory} e devolve só as da aplicação.
 * <p>
 * Filtro: tipo do bean no pacote base, fora de {@code controller} e {@code config}, e não anotado com
 * {@code @Configuration}/{@code @SpringBootApplication}.
 * <p>
 * Proxies de escopo: um bean {@code @RequestScope} vira DUAS definições, o proxy singleton
 * ({@code "scopedProbe"}) e o alvo de verdade ({@code "scopedTarget.scopedProbe"}, escopo request). O
 * proxy é descartado (ele tem um {@code scopedTarget.} correspondente) e o alvo aparece com o nome sem o
 * prefixo e lifetime {@code scoped}.
 * <p>
 * A interface do Spring Data ({@code springDataProductRepository}) fica de fora: o bean é um proxy JDK
 * gerado em runtime, fora do pacote da aplicação (e, se o tipo vier como interface, é descartado).
 * <p>
 * Equivalente .NET: {@code builder.Services} (um {@code IServiceCollection}, que é só uma lista de
 * {@code ServiceDescriptor}) copiado para um {@code RegistrationCatalog}.
 */
@Service
public class ContainerIntrospectionService {

    private static final String SCOPED_TARGET_PREFIX = "scopedTarget.";

    private static final String BASE_PACKAGE = LkdInjecaoDependenciaApplication.class.getPackageName();
    private static final String CONTROLLER_PACKAGE = BASE_PACKAGE + ".controller";
    private static final String CONFIG_PACKAGE = BASE_PACKAGE + ".config";

    private final ConfigurableListableBeanFactory beanFactory;

    public ContainerIntrospectionService(ConfigurableListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    public List<Registration> applicationRegistrations() {
        List<Registration> result = new ArrayList<>();
        for (String beanName : beanFactory.getBeanDefinitionNames()) {
            if (beanFactory.containsBeanDefinition(SCOPED_TARGET_PREFIX + beanName)) {
                continue; // proxy de escopo: o alvo ("scopedTarget.x") é que representa o bean
            }
            Class<?> type = resolveType(beanName);
            if (type == null || type.isInterface() || !isApplicationClass(type)) {
                continue;
            }
            BeanDefinition definition = beanFactory.getMergedBeanDefinition(beanName);
            if (definition.isAbstract()) {
                continue;
            }
            result.add(new Registration(
                    contractOf(type),
                    type.getSimpleName(),
                    lifetimeOf(definition.getScope()),
                    beanName.startsWith(SCOPED_TARGET_PREFIX) ? beanName.substring(SCOPED_TARGET_PREFIX.length()) : beanName));
        }
        result.sort(Comparator.comparing(Registration::contract)
                .thenComparing(Registration::implementation)
                .thenComparing(Registration::name, Comparator.nullsFirst(Comparator.naturalOrder())));
        return result;
    }

    private Class<?> resolveType(String beanName) {
        try {
            Class<?> type = beanFactory.getType(beanName);
            return type == null ? null : ClassUtils.getUserClass(type);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static boolean isApplicationClass(Class<?> type) {
        String pkg = type.getPackageName();
        if (!(pkg.equals(BASE_PACKAGE) || pkg.startsWith(BASE_PACKAGE + "."))) {
            return false;
        }
        if (pkg.startsWith(CONTROLLER_PACKAGE) || pkg.startsWith(CONFIG_PACKAGE)) {
            return false;
        }
        return !AnnotatedElementUtils.hasAnnotation(type, Configuration.class)
                && !AnnotatedElementUtils.hasAnnotation(type, SpringBootApplication.class);
    }

    /** Primeira interface da aplicação implementada pela classe; senão, a própria classe. */
    private static String contractOf(Class<?> type) {
        for (Class<?> candidate : ClassUtils.getAllInterfacesForClass(type)) {
            if (candidate.getPackageName().startsWith(BASE_PACKAGE)) {
                return candidate.getSimpleName();
            }
        }
        return type.getSimpleName();
    }

    /** singleton/"" -> singleton, request -> scoped, prototype -> transient. */
    static String lifetimeOf(String scope) {
        if (scope == null || scope.isEmpty() || ConfigurableBeanFactory.SCOPE_SINGLETON.equals(scope)) {
            return "singleton";
        }
        if (WebApplicationContext.SCOPE_REQUEST.equals(scope)) {
            return "scoped";
        }
        if (ConfigurableBeanFactory.SCOPE_PROTOTYPE.equals(scope)) {
            return "transient";
        }
        return scope; // session, application...: não há equivalente direto no .NET
    }
}
