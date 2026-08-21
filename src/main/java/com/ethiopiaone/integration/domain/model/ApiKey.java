// domain/model/ApiKey.java
package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;
import com.ethiopiaone.integration.domain.enums.ApiKeyStatus;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.enums.ContentType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ApiKey {

    // =========================
    // Identity
    // =========================
    private UUID id;
    private String keyHash;           // SHA-256 only (NEVER raw key)
    private String keyPrefix;         // eth1_test_xxx (safe display)
    private String name;              // "service-catalog-dev-key"

    // =========================
    // Consumer Identity
    // =========================
    private String consumerService;   // service-catalog
    private String agencyCode;        // ALL, MOF, ERCA, IMMIGRATION

    // =========================
    // OAuth / Machine Identity
    // =========================
    private String clientId;          // Keycloak / service identity
    private String clientSecret;     // optional for M2M auth

    // =========================
    // Environment & Status
    // =========================
    private ApiKeyEnvironment environment;
    private ApiKeyStatus status;

    // =========================
    // Lifecycle
    // =========================
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private LocalDateTime lastUsedAt;
    private LocalDateTime revokedAt;

    // =========================
    // Integration Metadata
    // =========================
    private IntegrationType integrationType;
    private String baseUrl;
    private String apiVersion;
    private int timeoutSeconds;
    private ContentType contentType;
    private String description;

    // =========================
    // Resilience & Control
    // =========================
    private boolean enabled;
    private boolean circuitBreakerEnabled;
    private boolean idempotencyEnabled;
    private int rateLimit;
    private int cacheTtlSeconds;

    private String allowedEndpoints;

    // =========================
    // Webhooks (async integrations)
    // =========================
    private String webhookUrl;
    private String webhookSecret;

    // =========================
    // Factory
    // =========================
    public static ApiKey create(
            String keyHash,
            String keyPrefix,
            String name,
            String consumerService,
            String agencyCode,
            ApiKeyEnvironment environment,
            LocalDateTime expiresAt
    ) {
        return ApiKey.builder()
                .id(UUID.randomUUID())
                .keyHash(keyHash)
                .keyPrefix(keyPrefix)
                .name(name)
                .consumerService(consumerService)
                .agencyCode(agencyCode)
                .environment(environment)
                .status(ApiKeyStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .expiresAt(expiresAt)
                .enabled(true)
                .build();
    }

    // =========================
    // Validation
    // =========================
    public boolean isValid() {
        return status == ApiKeyStatus.ACTIVE
                && enabled
                && (expiresAt == null || expiresAt.isAfter(LocalDateTime.now()));
    }

    // =========================
    // Lifecycle operations
    // =========================
    public ApiKey revoke() {
        return this.toBuilder()
                .status(ApiKeyStatus.REVOKED)
                .revokedAt(LocalDateTime.now())
                .build();
    }

    public ApiKey markUsed() {
        return this.toBuilder()
                .lastUsedAt(LocalDateTime.now())
                .build();
    }

    public ApiKey expire() {
        return this.toBuilder()
                .status(ApiKeyStatus.EXPIRED)
                .build();
    }
}