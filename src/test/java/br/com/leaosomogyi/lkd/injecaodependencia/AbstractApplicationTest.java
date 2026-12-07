package br.com.leaosomogyi.lkd.injecaodependencia;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.leaosomogyi.lkd.injecaodependencia.repository.InMemoryProductRepository;
import br.com.leaosomogyi.lkd.injecaodependencia.repository.ProductRepository;

/**
 * Base dos testes com o contexto INTEIRO ({@code @SpringBootTest}): container real, escopos reais,
 * proxies reais, {@code BeanRegistrar} real.
 * <p>
 * Sem Mongo no ar: o bean {@code mongoProductRepository} é trocado por um fake em memória com
 * {@code @TestBean} (Spring Framework 6.2+). O decorator continua na cadeia, porque ele pede o inner
 * pelo nome. O driver do Mongo é criado, mas conecta de forma preguiçosa e nunca é usado.
 * <p>
 * Todas as subclasses compartilham a mesma configuração, então o Spring reaproveita UM contexto.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractApplicationTest {

    @TestBean(name = "mongoProductRepository", methodName = "inMemoryProductRepository")
    protected ProductRepository mongoProductRepository;

    @Autowired
    protected MockMvc mvc;

    static ProductRepository inMemoryProductRepository() {
        return new InMemoryProductRepository();
    }
}
