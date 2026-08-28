package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ProcessDefinitionMetadataJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProcessDefinitionMetadataJpaRepository
        extends JpaRepository<ProcessDefinitionMetadataJpaEntity, Long> {

    Optional<ProcessDefinitionMetadataJpaEntity> findByProcessDefinitionKeyAndElementId(
            Long processDefinitionKey, String elementId);

    List<ProcessDefinitionMetadataJpaEntity> findByProcessDefinitionKeyOrderByElementIdAsc(
            Long processDefinitionKey);

    List<ProcessDefinitionMetadataJpaEntity> findByBpmnProcessId(String bpmnProcessId);

    List<ProcessDefinitionMetadataJpaEntity> findByElementId(String elementId);
}
