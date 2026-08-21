package com.ethiopiaone.integration.infrastructure.web.dto.integration;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.PayloadTemplate;

import java.util.UUID;

public record ServiceIntegrationResponse(

        // ---------------------------------------------------------------------
        // Core Integration Configuration
        // ---------------------------------------------------------------------

        UUID id,
        boolean enabled,
        IntegrationType integrationType,
        String baseUrl,
        String apiVersion,
        int timeoutSeconds,
        ContentType contentType,
        String description,

        // ---------------------------------------------------------------------
        // Authentication (non-sensitive only)
        // ---------------------------------------------------------------------

        String clientId,
        AuthenticationType authType,
        String tokenUrl,
        String username,
        String scope,
        String audience,

        // ---------------------------------------------------------------------
        // Runtime
        // ---------------------------------------------------------------------

        ConnectionStatus connectionStatus,
        boolean idempotencyEnabled,
        boolean circuitBreakerEnabled,
        int rateLimit,
        int cacheTtlSeconds,

        // ---------------------------------------------------------------------
        // HTTP Configuration
        // ---------------------------------------------------------------------

        String httpMethod,
        String destinationPath,
        PayloadTemplate payloadTemplate,
        String headersJson,

        // ---------------------------------------------------------------------
        // Webhook
        // ---------------------------------------------------------------------

        String webhookUrl

) {
}