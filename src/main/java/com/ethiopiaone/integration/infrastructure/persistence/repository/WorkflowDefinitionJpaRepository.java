package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.WorkflowDefinitionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WorkflowDefinitionJpaRepository
        extends JpaRepository<WorkflowDefinitionJpaEntity, UUID> {

    Optional<WorkflowDefinitionJpaEntity> findTopByBpmnProcessIdOrderByVersionDesc(
            String bpmnProcessId
    );

    Optional<WorkflowDefinitionJpaEntity> findByProcessDefinitionKey(
            Long processDefinitionKey
    );
}
