// domain/model/ApiKeyAccessLog.java
package com.ethiopiaone.integration.domain.model;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApiKeyAccessLog(
        UUID id,
        String apiKeyHash,        // which key was used
        String keyPrefix,         // eth1_test_A3kP — for display
        String consumerService,   // service-catalog
        String endpoint,          // /api/v1/citizens
        String httpMethod,        // GET, POST
        String clientIp,          // caller IP
        int responseStatus,       // 200, 401, 500
        long responseTimeMs,      // how long it took
        LocalDateTime timestamp
) {
    public static ApiKeyAccessLog of(
            String apiKeyHash,
            String keyPrefix,
            String consumerService,
            String endpoint,
            String httpMethod,
            String clientIp,
            int responseStatus,
            long responseTimeMs
    ) {
        return new ApiKeyAccessLog(
                UUID.randomUUID(),
                apiKeyHash,
                keyPrefix,
                consumerService,
                endpoint,
                httpMethod,
                clientIp,
                responseStatus,
                responseTimeMs,
                LocalDateTime.now()
        );
    }
}