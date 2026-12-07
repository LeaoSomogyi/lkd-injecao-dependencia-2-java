package br.com.leaosomogyi.lkd.injecaodependencia.pricing;

import java.util.List;

/**
 * Política pedida em {@code ?policy=} não existe no container. Vira 400 ProblemDetail
 * ("Unknown pricing policy") no {@code GlobalExceptionHandler}.
 */
public class UnknownPricingPolicyException extends RuntimeException {

    private final String policy;

    public UnknownPricingPolicyException(String policy, List<String> available) {
        super("Pricing policy '" + policy + "' does not exist. Available: " + String.join(", ", available) + ".");
        this.policy = policy;
    }

    public String getPolicy() {
        return policy;
    }
}
