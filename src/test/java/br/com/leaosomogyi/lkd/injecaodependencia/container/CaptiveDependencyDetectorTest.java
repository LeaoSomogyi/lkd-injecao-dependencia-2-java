package br.com.leaosomogyi.lkd.injecaodependencia.container;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

import br.com.leaosomogyi.lkd.injecaodependencia.AbstractApplicationTest;
import br.com.leaosomogyi.lkd.injecaodependencia.LkdInjecaoDependenciaApplication;

/**
 * "O que o Spring não tem pronto": a detecção da dependência cativa, que o .NET faz no startup com
 * {@code ValidateScopes}. Aqui, o {@link CaptiveDependencyDetector} roda sobre o contexto INTEIRO da
 * aplicação (mesmo setup sem Mongo dos outros testes).
 */
class CaptiveDependencyDetectorTest extends AbstractApplicationTest {

    @Autowired
    private ConfigurableListableBeanFactory beanFactory;

    @Test
    void pointsTheTransientProbeCapturedBySingletons() {
        List<String> captives = CaptiveDependencyDetector.detect(
                beanFactory, LkdInjecaoDependenciaApplication.class.getPackageName());

        assertThat(captives).contains(
                "diController -> transientProbe",
                "lifetimeService -> transientProbe");
    }

    @Test
    void requestScopedDependenciesAreProxiesAndNotCaptive() {
        List<String> captives = CaptiveDependencyDetector.detect(
                beanFactory, LkdInjecaoDependenciaApplication.class.getPackageName());

        assertThat(captives).noneMatch(finding -> finding.contains("scopedProbe"));
        assertThat(captives).noneMatch(finding -> finding.contains("requestContext"));
    }
}
