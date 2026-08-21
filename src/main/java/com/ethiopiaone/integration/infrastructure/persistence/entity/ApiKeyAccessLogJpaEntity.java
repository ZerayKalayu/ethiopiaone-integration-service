// infrastructure/persistence/entity/ApiKeyAccessLogJpaEntity.java
package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "api_key_access_logs",
        indexes = {
                @Index(name = "idx_log_key_hash",   columnList = "api_key_hash"),
                @Index(name = "idx_log_timestamp",  columnList = "timestamp DESC"),
                @Index(name = "idx_log_consumer",   columnList = "consumer_service")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyAccessLogJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "api_key_hash", nullable = false)
    private String apiKeyHash;

    @Column(name = "key_prefix", nullable = false)
    private String keyPrefix;

    @Column(name = "consumer_service", nullable = false)
    private String consumerService;

    @Column(name = "endpoint", nullable = false)
    private String endpoint;

    @Column(name = "http_method", nullable = false, length = 10)
    private String httpMethod;

    @Column(name = "client_ip")
    private String clientIp;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @Column(name = "response_time_ms", nullable = false)
    private long responseTimeMs;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private LocalDateTime timestamp;
}