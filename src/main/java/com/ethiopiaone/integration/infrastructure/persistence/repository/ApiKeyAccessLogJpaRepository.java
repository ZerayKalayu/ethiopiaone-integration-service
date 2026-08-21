// infrastructure/persistence/repository/ApiKeyAccessLogJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ApiKeyAccessLogJpaEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ApiKeyAccessLogJpaRepository
        extends JpaRepository<ApiKeyAccessLogJpaEntity, UUID> {

    // ── By API Key Hash ───────────────────────────────────────────────────────
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.apiKeyHash = :hash " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findByApiKeyHash(
            @Param("hash") String apiKeyHash);

    // ── By Key Prefix ─────────────────────────────────────────────────────────
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.keyPrefix = :prefix " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findByKeyPrefix(
            @Param("prefix") String keyPrefix);

    // ── By Consumer Service ───────────────────────────────────────────────────
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.consumerService = :service " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findByConsumerService(
            @Param("service") String consumerService);

    // ── By Endpoint ───────────────────────────────────────────────────────────
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.endpoint = :endpoint " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findByEndpoint(
            @Param("endpoint") String endpoint);

    // ── Since a point in time ─────────────────────────────────────────────────
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.timestamp > :since " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findSince(
            @Param("since") LocalDateTime since);

    // ── By Key Hash Since ─────────────────────────────────────────────────────
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.apiKeyHash = :hash " +
            "AND l.timestamp > :since " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findByApiKeyHashSince(
            @Param("hash") String apiKeyHash,
            @Param("since") LocalDateTime since);

    // ── Count for rate limiting ───────────────────────────────────────────────
    @Query("SELECT COUNT(l) FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.apiKeyHash = :hash " +
            "AND l.timestamp > :since")
    long countByApiKeyHashSince(
            @Param("hash") String apiKeyHash,
            @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(l) FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.consumerService = :service " +
            "AND l.timestamp > :since")
    long countByConsumerServiceSince(
            @Param("service") String consumerService,
            @Param("since") LocalDateTime since);

    // ── Recent N entries for admin UI ─────────────────────────────────────────
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.apiKeyHash = :hash " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findRecentByApiKeyHash(
            @Param("hash") String apiKeyHash,
            Pageable pageable);
}


/*
// infrastructure/persistence/repository/ApiKeyAccessLogJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ApiKeyAccessLogJpaEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ApiKeyAccessLogJpaRepository
        extends JpaRepository<ApiKeyAccessLogJpaEntity, UUID> {

    List<ApiKeyAccessLogJpaEntity> findByApiKeyHashOrderByTimestampDesc(
            String apiKeyHash);

    List<ApiKeyAccessLogJpaEntity> findByConsumerServiceOrderByTimestampDesc(
            String consumerService);

    List<ApiKeyAccessLogJpaEntity> findByEndpointOrderByTimestampDesc(
            String endpoint);
    List<ApiKeyAccessLogJpaEntity> findByApiKeyHashAndTimestampAfterOrderByTimestampDesc(
            String apiKeyHash, LocalDateTime since);

    long countByApiKeyHashAndTimestampAfter(
            String apiKeyHash, LocalDateTime since);

    long countByConsumerServiceAndTimestampAfter(
            String consumerService, LocalDateTime since);

    // Top N most recent entries for a key
    @Query("SELECT l FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.apiKeyHash = :apiKeyHash " +
            "ORDER BY l.timestamp DESC")
    List<ApiKeyAccessLogJpaEntity> findRecentByApiKeyHash(
            String apiKeyHash, Pageable pageable);


    // How many calls in the last hour per key
    @Query("SELECT COUNT(l) FROM ApiKeyAccessLogJpaEntity l " +
            "WHERE l.apiKeyHash = :hash " +
            "AND l.timestamp > :since")
    long countRecentCalls(String hash, LocalDateTime since);
}*/
