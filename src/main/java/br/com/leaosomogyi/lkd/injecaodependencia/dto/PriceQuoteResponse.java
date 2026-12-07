package br.com.leaosomogyi.lkd.injecaodependencia.dto;

import java.math.BigDecimal;

/**
 * Resposta de GET /api/products/{id}/price:
 * {@code { "productId", "policy", "basePrice", "discountPercent", "finalPrice" }}.
 */
public record PriceQuoteResponse(
        String productId,
        String policy,
        BigDecimal basePrice,
        int discountPercent,
        BigDecimal finalPrice) {
}
