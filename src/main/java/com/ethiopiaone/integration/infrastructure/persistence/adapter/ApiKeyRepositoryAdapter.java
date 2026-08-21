package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.ApiKeyRepository;
import com.ethiopiaone.integration.domain.model.ApiKey;
import com.ethiopiaone.integration.domain.enums.ApiKeyStatus;
import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.ApiKeyPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ApiKeyJpaRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ApiKeyRepositoryAdapter implements ApiKeyRepository {

    private final ApiKeyJpaRepository jpaRepository;
    private final ApiKeyPersistenceMapper mapper;

    // =========================
    // BASIC PERSISTENCE
    // =========================
    @Override
    public ApiKey save(ApiKey apiKey) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(apiKey))
        );
    }

    @Override
    public Optional<ApiKey> findById(UUID id) {
        return jpaRepository.findById(id)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<ApiKey> findByKeyHash(String keyHash) {
        return jpaRepository.findByKeyHash(keyHash)
                .map(mapper::toDomain);
    }

    @Override
    public List<ApiKey> findAll() {
        return jpaRepository.findAll()
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    // =========================
    // CONSUMER QUERIES
    // =========================
    @Override
    public List<ApiKey> findByConsumerService(String consumerService) {
        return jpaRepository.findByConsumerService(consumerService)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<ApiKey> findByAgencyCode(String agencyCode) {
        return jpaRepository.findByAgencyCode(agencyCode)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    // =========================
    // SECURITY LOOKUPS
    // =========================
    @Override
    public Optional<ApiKey> findActiveByKeyHash(String keyHash) {
        return jpaRepository.findActiveByKeyHash(keyHash)
                .map(mapper::toDomain);
    }

    @Override
    public List<ApiKey> findByStatus(ApiKeyStatus status) {
        return jpaRepository.findByStatus(status)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<ApiKey> findByEnvironment(ApiKeyEnvironment environment) {
        return jpaRepository.findByEnvironment(environment)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    // =========================
    // INTEGRATION FILTERS
    // =========================
    @Override
    public List<ApiKey> findByIntegrationType(String integrationType) {
        return jpaRepository.findByIntegrationType(
                        IntegrationType.valueOf(integrationType)
                )
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<ApiKey> findByBaseUrl(String baseUrl) {
        return jpaRepository.findByBaseUrl(baseUrl)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }


    // =========================
    // LIFECYCLE OPERATIONS
    // =========================
    @Override
    public List<ApiKey> findExpiredKeys() {
        return jpaRepository.findAll()
                .stream()
                .filter(k -> k.getExpiresAt() != null &&
                        k.getExpiresAt().isBefore(LocalDateTime.now()))
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<ApiKey> findRevokedKeys() {
        return jpaRepository.findByStatus(ApiKeyStatus.REVOKED)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    // =========================
    // MANAGEMENT
    // =========================
    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public long countByConsumerService(String consumerService) {
        return jpaRepository.countByConsumerService(consumerService);
    }
}