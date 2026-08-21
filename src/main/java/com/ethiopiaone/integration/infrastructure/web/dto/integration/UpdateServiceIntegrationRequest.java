package com.ethiopiaone.integration.infrastructure.web.dto.integration;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.PayloadTemplate;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record UpdateServiceIntegrationRequest(

        // ---------------------------------------------------------------------
        // Core Integration Configuration
        // ---------------------------------------------------------------------

        boolean enabled,

        @NotNull(message = "Integration type is required")
        IntegrationType integrationType,

        @NotBlank(message = "Base URL is required")
        @Pattern(
                regexp = "^https?://.*",
                message = "Base URL must start with http:// or https://"
        )
        String baseUrl,

        String apiVersion,

        @Min(value = 1, message = "Timeout must be at least 1 second")
        @Max(value = 120, message = "Timeout cannot exceed 120 seconds")
        int timeoutSeconds,

        @NotNull(message = "Content type is required")
        ContentType contentType,

        String description,

        // ---------------------------------------------------------------------
        // Authentication
        // ---------------------------------------------------------------------

        String apiKey,

        String apiSecret,

        String clientId,

        String clientSecret,

        AuthenticationType authType,

        String tokenUrl,

        String username,

        String password,

        String scope,

        String audience,

        // ---------------------------------------------------------------------
        // Runtime
        // ---------------------------------------------------------------------

        boolean idempotencyEnabled,

        boolean circuitBreakerEnabled,

        @Min(value = 1, message = "Rate limit must be at least 1")
        int rateLimit,

        @Min(value = 0, message = "Cache TTL cannot be negative")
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

        String webhookUrl,

        String webhookSecret

) {
}