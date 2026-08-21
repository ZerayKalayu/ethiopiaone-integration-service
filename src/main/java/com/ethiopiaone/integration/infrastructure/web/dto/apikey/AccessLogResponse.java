// infrastructure/web/dto/apikey/AccessLogResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.apikey;

import java.time.LocalDateTime;

public record AccessLogResponse(
        String keyPrefix,
        String consumerService,
        String endpoint,
        String httpMethod,
        String clientIp,
        int responseStatus,
        long responseTimeMs,
        LocalDateTime timestamp
) {}