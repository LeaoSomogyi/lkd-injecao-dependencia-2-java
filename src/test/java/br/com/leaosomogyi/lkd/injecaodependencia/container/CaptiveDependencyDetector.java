package br.com.leaosomogyi.lkd.injecaodependencia.container;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.util.ClassUtils;

/**
 * Detector de <b>dependência cativa</b>: singletons da aplicação que seguram um bean {@code prototype}.
 * <p>
 * <b>O .NET faz isso no {@code BuildServiceProvider}; aqui eu escrevi à mão.</b> No ASP.NET Core, com
 * {@code ValidateScopes}/{@code ValidateOnBuild}, o container recusa no startup um scoped dentro de um
 * singleton. O Spring não tem equivalente: prototype injetado em singleton (sem proxy) simplesmente
 * vira cativo, em silêncio.
 * <p>
 * Como funciona: para cada singleton cujo tipo está no pacote base, percorre
 * {@code beanFactory.getDependenciesForBean(beanName)} (o container anota quem foi injetado em quem) e
 * aponta as dependências cujo {@code BeanDefinition.getScope()} é {@code prototype}. As de
 * {@code @RequestScope} chegam como proxy singleton e NÃO são cativas: nomes com prefixo
 * {@code scopedTarget.} são ignorados.
 * <p>
 * Plano B: se o container não registrou nenhuma dependência para um singleton, o detector olha os
 * parâmetros dos construtores da classe e procura beans prototype desses tipos.
 * <p>
 * Fica em {@code src/test} de propósito: é uma ferramenta de verificação, não entra na aplicação nem no
 * {@code /api/di/registrations}.
 */
public final class CaptiveDependencyDetector {

    private static final String SCOPED_TARGET_PREFIX = "scopedTarget.";

    private CaptiveDependencyDetector() {
    }

    /**
     * @return lista {@code "<singleton> -> <dependência prototype>"}, sem repetição, na ordem das definições.
     */
    public static List<String> detect(ConfigurableListableBeanFactory beanFactory, String basePackage) {
        Set<String> findings = new LinkedHashSet<>();
        for (String beanName : beanFactory.getBeanDefinitionNames()) {
            if (beanName.startsWith(SCOPED_TARGET_PREFIX)) {
                continue;
            }
            BeanDefinition definition = beanFactory.getMergedBeanDefinition(beanName);
            if (!definition.isSingleton() || definition.isAbstract()) {
                continue;
            }
            Class<?> type = typeOf(beanFactory, beanName);
            if (type == null || !type.getPackageName().startsWith(basePackage)) {
                continue;
            }

            String[] dependencies = beanFactory.getDependenciesForBean(beanName);
            if (dependencies.length > 0) {
                for (String dependency : dependencies) {
                    if (isPrototype(beanFactory, dependency)) {
                        findings.add(beanName + " -> " + dependency);
                    }
                }
            } else {
                findings.addAll(fromConstructors(beanFactory, beanName, type));
            }
        }
        return new ArrayList<>(findings);
    }

    private static boolean isPrototype(ConfigurableListableBeanFactory beanFactory, String dependency) {
        if (dependency.startsWith(SCOPED_TARGET_PREFIX) || !beanFactory.containsBeanDefinition(dependency)) {
            return false;
        }
        return ConfigurableBeanFactory.SCOPE_PROTOTYPE.equals(beanFactory.getMergedBeanDefinition(dependency).getScope());
    }

    /** Plano B: parâmetros de construtor -> beans prototype desse tipo. */
    private static List<String> fromConstructors(ConfigurableListableBeanFactory beanFactory, String beanName, Class<?> type) {
        List<String> result = new ArrayList<>();
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            for (Class<?> parameterType : constructor.getParameterTypes()) {
                for (String candidate : beanFactory.getBeanNamesForType(parameterType, true, false)) {
                    if (isPrototype(beanFactory, candidate)) {
                        result.add(beanName + " -> " + candidate);
                    }
                }
            }
        }
        return result;
    }

    private static Class<?> typeOf(ConfigurableListableBeanFactory beanFactory, String beanName) {
        try {
            Class<?> type = beanFactory.getType(beanName);
            return type == null ? null : ClassUtils.getUserClass(type);
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
