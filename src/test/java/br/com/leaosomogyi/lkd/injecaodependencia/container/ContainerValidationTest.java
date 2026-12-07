package br.com.leaosomogyi.lkd.injecaodependencia.container;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCurrentlyInCreationException;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Scope;

/**
 * Peça 5: o que o container do Spring valida (e o que não valida) no startup.
 * <p>
 * O "ValidateOnBuild" do Spring é o refresh do contexto: todo singleton é criado no startup, então um
 * grafo impossível (ciclo por construtor, bean ausente, dois candidatos sem desempate) derruba a
 * aplicação antes da primeira requisição. O que ele NÃO valida é a dependência cativa (prototype dentro
 * de singleton): para isso existe o {@link CaptiveDependencyDetector}, escrito à mão.
 */
class ContainerValidationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner();

    // ------------------------------------------------------------------ (a) ciclo por construtor

    static class ChickenService {
        ChickenService(EggService egg) {
        }
    }

    static class EggService {
        EggService(ChickenService chicken) {
        }
    }

    /**
     * Ciclo por CONSTRUTOR falha sempre (não há como criar um sem o outro). A
     * {@code spring.main.allow-circular-references=false} do application.yml governa os ciclos por
     * campo/setter, que o Spring conseguiria "remendar" com referências antecipadas.
     */
    @Test
    void constructorCycleFailsAtStartup() {
        runner.withUserConfiguration(ChickenService.class, EggService.class)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causes(context.getStartupFailure()))
                            .anyMatch(BeanCurrentlyInCreationException.class::isInstance);
                });
    }

    // ------------------------------------------------------------------ (b) a cativa passa em silêncio

    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    static class Prototype {
    }

    static class SingletonHolder {
        private final Prototype prototype;

        SingletonHolder(Prototype prototype) {
            this.prototype = prototype;
        }

        Prototype prototype() {
            return prototype;
        }
    }

    @Test
    void prototypeInsideSingletonIsCapturedSilently() {
        runner.withUserConfiguration(Prototype.class, SingletonHolder.class)
                .run(context -> {
                    assertThat(context).hasNotFailed(); // o Spring sobe sem reclamar...

                    // ...o prototype "de verdade" é novo a cada getBean...
                    assertThat(context.getBean(Prototype.class)).isNotSameAs(context.getBean(Prototype.class));

                    // ...mas o que está dentro do singleton é sempre o mesmo objeto: cativo.
                    Prototype first = context.getBean(SingletonHolder.class).prototype();
                    Prototype second = context.getBean(SingletonHolder.class).prototype();
                    assertThat(first).isSameAs(second);
                });
    }

    private static List<Throwable> causes(Throwable failure) {
        List<Throwable> chain = new ArrayList<>();
        for (Throwable current = failure; current != null && !chain.contains(current); current = current.getCause()) {
            chain.add(current);
        }
        return chain;
    }
}
