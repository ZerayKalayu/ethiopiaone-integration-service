package com.ethiopiaone.integration.infrastructure.web.dto.apikey;

import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;

import java.time.LocalDateTime;
import java.util.UUID;

public record CreateApiKeyResponse(
        UUID id,
        String rawKey,
        String keyPrefix,
        String name,
        String consumerService,
        String agencyCode,
        ApiKeyEnvironment environment,
        LocalDateTime expiresAt,
        String warning
) {}

