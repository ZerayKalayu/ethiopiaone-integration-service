// infrastructure/web/dto/integration/CreateServiceIntegrationRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.integration;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.PayloadTemplate;
import jakarta.validation.constraints.*;

public record CreateServiceIntegrationRequest(

        // Core
        @NotNull IntegrationType integrationType,
        @NotBlank String baseUrl,
        String apiVersion,

        @Min(1) @Max(120)
        int timeoutSeconds,

        @NotNull ContentType contentType,
        String description,

        // Authentication
        String apiKey,
        String apiSecret,
        String clientId,
        String clientSecret,

        @NotNull AuthenticationType authType,

        String tokenUrl,
        String username,
        String password,
        String scope,
        String audience,

        // Runtime
        boolean idempotencyEnabled,
        boolean circuitBreakerEnabled,
        int rateLimit,
        int cacheTtlSeconds,

        // HTTP CONFIG (THIS IS WHERE YOUR QUESTION IS)
        String httpMethod,
        String destinationPath,
        PayloadTemplate payloadTemplate,
        String headersJson,

        // Webhook
        String webhookUrl,
        String webhookSecret
) {}