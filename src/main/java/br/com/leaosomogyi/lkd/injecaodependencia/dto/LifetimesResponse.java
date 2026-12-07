package br.com.leaosomogyi.lkd.injecaodependencia.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Resposta de GET /api/di/lifetimes (mesmas chaves no repo .NET).
 * <p>
 * {@code transient} é palavra reservada em Java, daí o {@code @JsonProperty} (o Jackson 3 mantém as
 * anotações no pacote {@code com.fasterxml.jackson.annotation}).
 */
public record LifetimesResponse(
        String stack,
        String requestId,
        Comparison singleton,
        Comparison scoped,
        @JsonProperty("transient") Comparison transientProbe,
        FromProvider transientFromProvider,
        Created created) {

    /** Sonda injetada no controller x sonda injetada no LifetimeService. */
    public record Comparison(String controller, String service, boolean same) {

        public static Comparison of(String controller, String service) {
            return new Comparison(controller, service, controller.equals(service));
        }
    }

    /** Dois pedidos seguidos ao {@code ObjectProvider<TransientProbe>}. */
    public record FromProvider(String first, String second, boolean same) {

        public static FromProvider of(String first, String second) {
            return new FromProvider(first, second, first.equals(second));
        }
    }

    /** Contadores estáticos de instâncias criadas. */
    public record Created(long singleton, long scoped, @JsonProperty("transient") long transientCount) {
    }
}
