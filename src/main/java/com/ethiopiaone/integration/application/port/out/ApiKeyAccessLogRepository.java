// application/port/out/ApiKeyAccessLogRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.ApiKeyAccessLog;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ApiKeyAccessLogRepository {

    // ── Write ─────────────────────────────────────────────────────────────────
    ApiKeyAccessLog save(ApiKeyAccessLog log);

    // ── Read by key ───────────────────────────────────────────────────────────
    List<ApiKeyAccessLog> findByApiKeyHash(String apiKeyHash);

    List<ApiKeyAccessLog> findByKeyPrefix(String keyPrefix);

    // ── Read by consumer ──────────────────────────────────────────────────────
    List<ApiKeyAccessLog> findByConsumerService(String consumerService);

    // ── Read by endpoint ──────────────────────────────────────────────────────
    List<ApiKeyAccessLog> findByEndpoint(String endpoint);

    // ── Read by time window ───────────────────────────────────────────────────
    List<ApiKeyAccessLog> findByTimestampAfter(LocalDateTime since);

    List<ApiKeyAccessLog> findByApiKeyHashAndTimestampAfter(
            String apiKeyHash, LocalDateTime since);

    // ── Counts (for rate limiting / abuse detection) ──────────────────────────
    long countByApiKeyHashAndTimestampAfter(
            String apiKeyHash, LocalDateTime since);

    long countByConsumerServiceAndTimestampAfter(
            String consumerService, LocalDateTime since);

    // ── Pagination-friendly list for admin UI ─────────────────────────────────
    List<ApiKeyAccessLog> findRecentByApiKeyHash(
            String apiKeyHash, int limit);
}