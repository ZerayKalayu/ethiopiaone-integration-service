package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.WorkflowInstanceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WorkflowInstanceJpaRepository
        extends JpaRepository<WorkflowInstanceJpaEntity, UUID> {

    Optional<WorkflowInstanceJpaEntity> findByProcessInstanceKey(Long processInstanceKey);

    Optional<WorkflowInstanceJpaEntity> findByCitizenApplicationId(UUID citizenApplicationId);

    Optional<WorkflowInstanceJpaEntity> findByBusinessKey(String businessKey);
}
