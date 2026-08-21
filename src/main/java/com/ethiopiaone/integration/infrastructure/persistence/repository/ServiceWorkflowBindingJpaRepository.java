package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceWorkflowBindingJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ServiceWorkflowBindingJpaRepository
        extends JpaRepository<ServiceWorkflowBindingJpaEntity, UUID> {

    Optional<ServiceWorkflowBindingJpaEntity> findByServiceId(UUID serviceId);

    Optional<ServiceWorkflowBindingJpaEntity> findByServiceCategory(String serviceCategory);
}
