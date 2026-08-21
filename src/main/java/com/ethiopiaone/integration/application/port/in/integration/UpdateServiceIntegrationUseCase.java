package com.ethiopiaone.integration.application.port.in.integration;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.PayloadTemplate;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;

import java.util.UUID;

public interface UpdateServiceIntegrationUseCase {

    record Command(

            // Aggregate identifier
            UUID integrationId,
            boolean enabled,

            // -----------------------------------------------------------------
            // Core Integration Configuration
            // -----------------------------------------------------------------

            IntegrationType integrationType,
            String baseUrl,
            String apiVersion,
            int timeoutSeconds,
            ContentType contentType,
            String description,

            // -----------------------------------------------------------------
            // Authentication
            // -----------------------------------------------------------------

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

            // -----------------------------------------------------------------
            // Runtime
            // -----------------------------------------------------------------

            boolean idempotencyEnabled,
            boolean circuitBreakerEnabled,
            int rateLimit,
            int cacheTtlSeconds,

            // -----------------------------------------------------------------
            // HTTP Configuration
            // -----------------------------------------------------------------

            String httpMethod,
            String destinationPath,
            PayloadTemplate payloadTemplate,
            String headersJson,

            // -----------------------------------------------------------------
            // Webhook
            // -----------------------------------------------------------------

            String webhookUrl,
            String webhookSecret

    ) {
    }

    ServiceIntegration update(Command command);
}