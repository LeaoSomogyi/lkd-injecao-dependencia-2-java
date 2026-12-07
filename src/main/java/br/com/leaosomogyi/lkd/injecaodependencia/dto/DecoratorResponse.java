package br.com.leaosomogyi.lkd.injecaodependencia.dto;

import java.util.List;
import java.util.Map;

/**
 * Resposta de GET /api/di/decorator:
 * {@code { "chain": ["CountingProductRepository", "MongoProductRepository"], "calls": { "findAll": 0, ... } }}.
 */
public record DecoratorResponse(List<String> chain, Map<String, Long> calls) {
}
