package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;
import com.ethiopiaone.integration.domain.enums.ApiKeyStatus;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.enums.ContentType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "api_keys", schema = "public")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyJpaEntity {

    // =========================
    // Identity
    // =========================
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "key_hash", nullable = false, unique = true)
    private String keyHash;

    @Column(name = "key_prefix", nullable = false)
    private String keyPrefix;

    @Column(name = "name", nullable = false)
    private String name;

    // =========================
    // Consumer Identity
    // =========================
    @Column(name = "consumer_service", nullable = false)
    private String consumerService;

    @Column(name = "agency_code", nullable = false)
    private String agencyCode;

    // =========================
    // OAuth / Machine Identity
    // =========================
    @Column(name = "client_id")
    private String clientId;

    @Column(name = "client_secret")
    private String clientSecret;

    // =========================
    // Environment & Status
    // =========================
    @Enumerated(EnumType.STRING)
    @Column(name = "environment", nullable = false)
    private ApiKeyEnvironment environment;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ApiKeyStatus status;

    // =========================
    // Lifecycle
    // =========================
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    // =========================
    // Integration Metadata
    // =========================
    @Enumerated(EnumType.STRING)
    @Column(name = "integration_type")
    private IntegrationType integrationType;

    @Column(name = "base_url")
    private String baseUrl;

    @Column(name = "api_version")
    private String apiVersion;

    @Column(name = "timeout_seconds")
    private int timeoutSeconds;

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type")
    private ContentType contentType;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // =========================
    // Resilience & Control
    // =========================
    @Column(name = "enabled")
    private boolean enabled;

    @Column(name = "circuit_breaker_enabled")
    private boolean circuitBreakerEnabled;

    @Column(name = "idempotency_enabled")
    private boolean idempotencyEnabled;

    @Column(name = "rate_limit")
    private int rateLimit;

    @Column(name = "cache_ttl_seconds")
    private int cacheTtlSeconds;

    // =========================
    // Webhooks
    // =========================
    @Column(name = "webhook_url")
    private String webhookUrl;

    @Column(name = "webhook_secret")
    private String webhookSecret;

    // Add to ApiKeyJpaEntity.java
    @Column(name = "allowed_endpoints", columnDefinition = "TEXT")
    private String allowedEndpoints;
// null = ALL endpoints allowed
// "/api/v1/citizens,/api/v1/service-requests" = scoped
}