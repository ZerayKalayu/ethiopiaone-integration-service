package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import lombok.*;

import java.util.UUID;

@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServiceIntegration {

    // -------------------------------------------------------------------------
    // Core Integration Configuration
    // -------------------------------------------------------------------------

    private UUID id;

    private boolean enabled;

    private IntegrationType integrationType;

    private String baseUrl;

    private String apiVersion;

    private int timeoutSeconds;

    private ContentType contentType;

    private String description;

    // -------------------------------------------------------------------------
    // Authentication
    // -------------------------------------------------------------------------

    private String apiKey;

    private String apiSecret;

    private String clientId;

    private String clientSecret;

    private AuthenticationType authType;

    private String tokenUrl;

    private String username;

    private String password;

    private String scope;

    private String audience;

    // -------------------------------------------------------------------------
    // Runtime
    // -------------------------------------------------------------------------

    private ConnectionStatus connectionStatus;

    private boolean idempotencyEnabled;

    private boolean circuitBreakerEnabled;

    private int rateLimit;

    private int cacheTtlSeconds;

    // -------------------------------------------------------------------------
    // HTTP Configuration
    // -------------------------------------------------------------------------

    private String httpMethod;

    private String destinationPath;

    private PayloadTemplate payloadTemplate;

    private String headersJson;

    // -------------------------------------------------------------------------
    // Webhook
    // -------------------------------------------------------------------------

    private String webhookUrl;

    private String webhookSecret;

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    public static ServiceIntegration create(
            IntegrationType integrationType,
            String baseUrl,
            String apiVersion,
            int timeoutSeconds,
            ContentType contentType,
            String description
    ) {

        return ServiceIntegration.builder()
                .id(UUID.randomUUID())
                .enabled(true)
                .integrationType(integrationType)
                .baseUrl(baseUrl)
                .apiVersion(apiVersion)
                .timeoutSeconds(timeoutSeconds)
                .contentType(contentType)
                .description(description)
                .connectionStatus(ConnectionStatus.SIMULATED)
                .idempotencyEnabled(true)
                .circuitBreakerEnabled(true)
                .rateLimit(100)
                .cacheTtlSeconds(300)
                .build();
    }

    // -------------------------------------------------------------------------
    // Domain Behaviour
    // -------------------------------------------------------------------------

    public ServiceIntegration toggleEnabled() {
        return this.toBuilder()
                .enabled(!this.enabled)
                .build();
    }

    public ServiceIntegration markTested(ConnectionStatus status) {
        return this.toBuilder()
                .connectionStatus(status)
                .build();
    }

    public boolean isSimulated() {
        return connectionStatus == ConnectionStatus.SIMULATED;
    }
}