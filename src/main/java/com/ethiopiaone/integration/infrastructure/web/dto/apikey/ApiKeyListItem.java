// infrastructure/web/dto/apikey/ApiKeyListItem.java
package com.ethiopiaone.integration.infrastructure.web.dto.apikey;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApiKeyListItem(
        UUID id,
        String keyPrefix,
        String name,
        String consumerService,
        String agencyCode,
        String environment,
        String status,
        boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        LocalDateTime lastUsedAt,
        LocalDateTime revokedAt
) {}