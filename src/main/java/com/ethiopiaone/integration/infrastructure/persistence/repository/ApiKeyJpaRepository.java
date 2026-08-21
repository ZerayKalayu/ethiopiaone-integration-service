package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ApiKeyJpaEntity;
import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;
import com.ethiopiaone.integration.domain.enums.ApiKeyStatus;
import com.ethiopiaone.integration.domain.enums.IntegrationType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApiKeyJpaRepository
        extends JpaRepository<ApiKeyJpaEntity, UUID> {

    // =========================
    // BASIC LOOKUPS
    // =========================
    Optional<ApiKeyJpaEntity> findByKeyHash(String keyHash);

    Optional<ApiKeyJpaEntity> findByKeyPrefix(String keyPrefix);

    List<ApiKeyJpaEntity> findByConsumerService(String consumerService);

    List<ApiKeyJpaEntity> findByAgencyCode(String agencyCode);

    List<ApiKeyJpaEntity> findByStatus(ApiKeyStatus status);

    List<ApiKeyJpaEntity> findByEnvironment(ApiKeyEnvironment environment);

    List<ApiKeyJpaEntity> findByBaseUrl(String baseUrl);

    // =========================
    // SECURITY LOOKUPS
    // =========================
    @Query("""
        SELECT a FROM ApiKeyJpaEntity a
        WHERE a.keyHash = :keyHash
        AND a.status = 'ACTIVE'
        AND a.enabled = true
        AND (a.expiresAt IS NULL OR a.expiresAt > CURRENT_TIMESTAMP)
    """)
    Optional<ApiKeyJpaEntity> findActiveByKeyHash(String keyHash);

    // =========================
    // LIFECYCLE MANAGEMENT
    // =========================
    @Modifying
    @Query("""
        UPDATE ApiKeyJpaEntity a
        SET a.lastUsedAt = :usedAt
        WHERE a.id = :id
    """)
    void updateLastUsedAt(UUID id, LocalDateTime usedAt);

    @Modifying
    @Query("""
        UPDATE ApiKeyJpaEntity a
        SET a.status = 'REVOKED',
            a.revokedAt = :revokedAt
        WHERE a.id = :id
    """)
    void revokeById(UUID id, LocalDateTime revokedAt);

    @Modifying
    @Query("""
        UPDATE ApiKeyJpaEntity a
        SET a.status = 'EXPIRED'
        WHERE a.expiresAt IS NOT NULL
        AND a.expiresAt < CURRENT_TIMESTAMP
    """)
    int expireOldKeys();

    // =========================
    // MAINTENANCE QUERIES
    // =========================
    List<ApiKeyJpaEntity> findByEnabledTrue();

    List<ApiKeyJpaEntity> findByCircuitBreakerEnabled(boolean enabled);

    List<ApiKeyJpaEntity> findByIdempotencyEnabled(boolean enabled);

    List<ApiKeyJpaEntity> findByIntegrationType(IntegrationType integrationType);

    // =========================
    // METRICS / ANALYTICS
    // =========================
    long countByConsumerService(String consumerService);

    long countByStatus(ApiKeyStatus status);
}