// infrastructure/persistence/repository/RequestStatusHistoryJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.RequestStatusHistoryJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RequestStatusHistoryJpaRepository
        extends JpaRepository<RequestStatusHistoryJpaEntity, UUID> {

    List<RequestStatusHistoryJpaEntity> findByServiceRequestIdOrderByChangedAtAsc(
            UUID serviceRequestId
    );
}