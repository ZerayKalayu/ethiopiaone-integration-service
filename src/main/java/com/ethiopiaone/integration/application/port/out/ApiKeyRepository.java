package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.ApiKey;
import com.ethiopiaone.integration.domain.enums.ApiKeyStatus;
import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApiKeyRepository {

    // =========================
    // BASIC PERSISTENCE
    // =========================
    ApiKey save(ApiKey apiKey);

    Optional<ApiKey> findById(UUID id);

    Optional<ApiKey> findByKeyHash(String keyHash);

    List<ApiKey> findAll();

    // =========================
    // CONSUMER-BASED QUERIES
    // =========================
    List<ApiKey> findByConsumerService(String consumerService);

    List<ApiKey> findByAgencyCode(String agencyCode);

    // =========================
    // SECURITY / AUTH LOOKUPS
    // =========================
    Optional<ApiKey> findActiveByKeyHash(String keyHash);

    List<ApiKey> findByStatus(ApiKeyStatus status);

    List<ApiKey> findByEnvironment(ApiKeyEnvironment environment);

    // =========================
    // LIFECYCLE OPERATIONS
    // =========================
    List<ApiKey> findExpiredKeys();

    List<ApiKey> findRevokedKeys();

    // =========================
    // INTEGRATION FILTERS
    // =========================
    List<ApiKey> findByIntegrationType(String integrationType);

    List<ApiKey> findByBaseUrl(String baseUrl);

    // =========================
    // MANAGEMENT OPERATIONS
    // =========================
    void deleteById(UUID id);

    long countByConsumerService(String consumerService);
}