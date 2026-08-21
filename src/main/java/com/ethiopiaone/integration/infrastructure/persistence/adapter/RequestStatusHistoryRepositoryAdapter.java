// infrastructure/persistence/adapter/RequestStatusHistoryRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.RequestStatusHistoryRepository;
import com.ethiopiaone.integration.domain.model.RequestStatusHistory;
import com.ethiopiaone.integration.infrastructure.persistence.repository.RequestStatusHistoryJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RequestStatusHistoryRepositoryAdapter implements RequestStatusHistoryRepository {

    private final RequestStatusHistoryJpaRepository jpaRepository;
    private final RequestStatusHistoryPersistenceMapper mapper;

    @Override
    public RequestStatusHistory save(RequestStatusHistory history) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(history))
        );
    }

    @Override
    public List<RequestStatusHistory> findByServiceRequestId(UUID serviceRequestId) {
        return jpaRepository
                .findByServiceRequestIdOrderByChangedAtAsc(serviceRequestId)
                .stream().map(mapper::toDomain).toList();
    }
}