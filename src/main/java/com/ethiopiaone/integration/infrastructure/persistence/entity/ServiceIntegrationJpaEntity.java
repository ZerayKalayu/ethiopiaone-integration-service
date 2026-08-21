package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.PayloadTemplate;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.util.UUID;

@Entity
@Table(name = "service_integrations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceIntegrationJpaEntity {

    // -------------------------------------------------------------------------
    // Core Integration Configuration
    // -------------------------------------------------------------------------

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false)
    private boolean enabled;

    @Enumerated(EnumType.STRING)
    @Column(name = "integration_type", nullable = false)
    private IntegrationType integrationType;

    @Column(name = "base_url", nullable = false)
    private String baseUrl;

    @Column(name = "api_version")
    private String apiVersion;

    @Column(name = "timeout_seconds", nullable = false)
    private int timeoutSeconds;

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false)
    private ContentType contentType;

    @Column(columnDefinition = "TEXT")
    private String description;

    // -------------------------------------------------------------------------
    // Authentication
    // -------------------------------------------------------------------------

    @Column(name = "api_key")
    private String apiKey;

    @Column(name = "api_secret")
    private String apiSecret;

    @Column(name = "client_id")
    private String clientId;

    @Column(name = "client_secret")
    private String clientSecret;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_type")
    private AuthenticationType authType;

    @Column(name = "token_url")
    private String tokenUrl;

    @Column(name = "username")
    private String username;

    @Column(name = "password")
    private String password;

    @Column(name = "scope")
    private String scope;

    @Column(name = "audience")
    private String audience;

    // -------------------------------------------------------------------------
    // Runtime
    // -------------------------------------------------------------------------

    @Enumerated(EnumType.STRING)
    @Column(name = "connection_status")
    private ConnectionStatus connectionStatus;

    @Column(name = "idempotency_enabled")
    private boolean idempotencyEnabled;

    @Column(name = "circuit_breaker_enabled")
    private boolean circuitBreakerEnabled;

    @Column(name = "rate_limit")
    private int rateLimit;

    @Column(name = "cache_ttl_seconds")
    private int cacheTtlSeconds;

    // -------------------------------------------------------------------------
    // HTTP Configuration
    // -------------------------------------------------------------------------

    @Column(name = "http_method")
    private String httpMethod;

    @Column(name = "destination_path")
    private String destinationPath;

    @Type(JsonType.class)
    @Column(name = "payload_template", columnDefinition = "jsonb")
    private PayloadTemplate payloadTemplate;

    @Column(name = "headers_json", columnDefinition = "TEXT")
    private String headersJson;

    // -------------------------------------------------------------------------
    // Webhook
    // -------------------------------------------------------------------------

    @Column(name = "webhook_url")
    private String webhookUrl;

    @Column(name = "webhook_secret")
    private String webhookSecret;
}