// infrastructure/persistence/adapter/ApiKeyAccessLogRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.ApiKeyAccessLogRepository;
import com.ethiopiaone.integration.domain.model.ApiKeyAccessLog;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.ApiKeyAccessLogPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ApiKeyAccessLogJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ApiKeyAccessLogRepositoryAdapter
        implements ApiKeyAccessLogRepository {

    private final ApiKeyAccessLogJpaRepository jpaRepository;
    private final ApiKeyAccessLogPersistenceMapper mapper;

    @Override
    public ApiKeyAccessLog save(ApiKeyAccessLog log) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(log))
        );
    }

    @Override
    public List<ApiKeyAccessLog> findByApiKeyHash(String apiKeyHash) {
        return jpaRepository
                .findByApiKeyHash(apiKeyHash)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ApiKeyAccessLog> findByKeyPrefix(String keyPrefix) {
        return jpaRepository
                .findByKeyPrefix(keyPrefix)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ApiKeyAccessLog> findByConsumerService(String consumerService) {
        return jpaRepository
                .findByConsumerService(consumerService)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ApiKeyAccessLog> findByEndpoint(String endpoint) {
        return jpaRepository
                .findByEndpoint(endpoint)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ApiKeyAccessLog> findByTimestampAfter(LocalDateTime since) {
        return jpaRepository
                .findSince(since)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ApiKeyAccessLog> findByApiKeyHashAndTimestampAfter(
            String apiKeyHash, LocalDateTime since) {
        return jpaRepository
                .findByApiKeyHashSince(apiKeyHash, since)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public long countByApiKeyHashAndTimestampAfter(
            String apiKeyHash, LocalDateTime since) {
        return jpaRepository.countByApiKeyHashSince(apiKeyHash, since);
    }

    @Override
    public long countByConsumerServiceAndTimestampAfter(
            String consumerService, LocalDateTime since) {
        return jpaRepository
                .countByConsumerServiceSince(consumerService, since);
    }

    @Override
    public List<ApiKeyAccessLog> findRecentByApiKeyHash(
            String apiKeyHash, int limit) {
        return jpaRepository
                .findRecentByApiKeyHash(
                        apiKeyHash,
                        PageRequest.of(0, limit))
                .stream().map(mapper::toDomain).toList();
    }
}