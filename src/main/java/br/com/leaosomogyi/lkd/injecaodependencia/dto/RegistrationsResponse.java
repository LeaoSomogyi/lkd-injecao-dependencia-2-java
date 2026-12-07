package br.com.leaosomogyi.lkd.injecaodependencia.dto;

import java.util.List;

/**
 * Resposta de GET /api/di/registrations: os registros DA APLICAÇÃO no container.
 */
public record RegistrationsResponse(String stack, List<Registration> services) {

    /**
     * @param contract       primeira interface da aplicação implementada pela classe (senão, a própria classe)
     * @param implementation classe concreta (sem sufixo CGLIB)
     * @param lifetime       {@code singleton} | {@code scoped} | {@code transient}
     * @param name           nome do bean (no Spring todo bean tem um; no .NET só os keyed)
     */
    public record Registration(String contract, String implementation, String lifetime, String name) {
    }
}
