// infrastructure/persistence/repository/ServiceRequestJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceRequestJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ServiceRequestJpaRepository
        extends JpaRepository<ServiceRequestJpaEntity, UUID> {

    List<ServiceRequestJpaEntity> findByCitizenProfileId(UUID citizenProfileId);

    List<ServiceRequestJpaEntity> findByStatus(RequestStatus status);

    List<ServiceRequestJpaEntity> findByServiceIntegrationId(UUID serviceIntegrationId);
}