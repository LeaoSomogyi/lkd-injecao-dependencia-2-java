package br.com.leaosomogyi.lkd.injecaodependencia.context;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/**
 * Peça 2: um serviço <b>por requisição</b> com o correlation id.
 * <p>
 * Preenchido pelo {@link CorrelationIdFilter} no começo da requisição e lido por peças singleton
 * ({@code GlobalExceptionHandler}, {@code DiController}) que o recebem por construtor. Funciona porque
 * todas recebem o mesmo <b>proxy</b> ({@code @RequestScope}), que resolve a instância da requisição
 * corrente a cada chamada.
 * <p>
 * Equivalente .NET: {@code AddScoped<RequestContext>()}. Lá um singleton NÃO pode receber isto no
 * construtor (o {@code ValidateScopes} barra no startup): o middleware recebe como parâmetro do
 * {@code InvokeAsync} e o {@code IExceptionHandler} busca em {@code HttpContext.RequestServices}.
 */
@Component
@RequestScope
public class RequestContext {

    private String correlationId;

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }
}
