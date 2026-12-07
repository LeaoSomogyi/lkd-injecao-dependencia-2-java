package br.com.leaosomogyi.lkd.injecaodependencia.context;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Peça 2: preenche o {@link RequestContext} com o correlation id.
 * <ul>
 *   <li>Lê {@code X-Correlation-Id}; se ausente ou fora de {@code ^[A-Za-z0-9._-]{1,64}$}, gera um UUID.</li>
 *   <li>Devolve o valor no header da resposta (setado ANTES do chain: vale para 2xx, 4xx e 5xx).</li>
 *   <li>Coloca no MDC, e todo log da requisição sai com {@code [correlationId]}.</li>
 * </ul>
 * Este filtro é um <b>singleton</b> e recebe o {@link RequestContext} (request scope) <b>por construtor</b>:
 * o que chega é o proxy, então tudo bem.
 * <p>
 * <b>Atenção à ordem ({@code @Order(0)}):</b> o escopo de request só existe depois que o
 * {@code RequestContextFilter} do Boot ({@code OrderedRequestContextFilter}, order -105) publicou a
 * requisição no {@code RequestContextHolder}. Com {@code HIGHEST_PRECEDENCE} (como no post #1) este filtro
 * rodaria ANTES dele, e a chamada ao proxy lançaria {@code ScopeNotActiveException}. A ordem 0 é
 * "qualquer coisa depois de -105".
 * <p>
 * Equivalente .NET: middleware convencional que recebe o {@code RequestContext} como parâmetro do
 * {@code InvokeAsync} (method injection), porque o middleware também é singleton e lá não há proxy.
 */
@Component
@Order(0)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    /** Aceita só valores "bem comportados" para não abrir brecha de log injection. */
    private static final Pattern SAFE_VALUE = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    private final RequestContext requestContext;

    public CorrelationIdFilter(RequestContext requestContext) {
        this.requestContext = requestContext; // proxy de escopo, não a instância
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String correlationId = resolve(request.getHeader(HEADER));

        requestContext.setCorrelationId(correlationId); // o proxy resolve a instância DESTA requisição
        response.setHeader(HEADER, correlationId);
        MDC.put(MDC_KEY, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            // A thread volta para o pool do Tomcat: sem isso o próximo request herdaria o id.
            MDC.remove(MDC_KEY);
        }
    }

    static String resolve(String incoming) {
        if (incoming != null && SAFE_VALUE.matcher(incoming).matches()) {
            return incoming;
        }
        return UUID.randomUUID().toString();
    }
}
