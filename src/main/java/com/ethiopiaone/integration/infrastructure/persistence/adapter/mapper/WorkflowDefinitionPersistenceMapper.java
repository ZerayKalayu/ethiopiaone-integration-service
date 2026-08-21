package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import com.ethiopiaone.integration.infrastructure.persistence.entity.WorkflowDefinitionJpaEntity;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class WorkflowDefinitionPersistenceMapper {

    public WorkflowDefinitionJpaEntity toEntity(WorkflowDefinition domain) {
        return WorkflowDefinitionJpaEntity.builder()
                .id(domain.getId() != null ? domain.getId() : UUID.randomUUID())
                .bpmnProcessId(domain.getBpmnProcessId())
                .processDefinitionKey(domain.getProcessDefinitionKey())
                .version(domain.getVersion())
                .resourceName(domain.getResourceName())
                .deployedAt(domain.getDeployedAt())
                .build();
    }

    public WorkflowDefinition toDomain(WorkflowDefinitionJpaEntity entity) {
        return WorkflowDefinition.builder()
                .id(entity.getId())
                .bpmnProcessId(entity.getBpmnProcessId())
                .processDefinitionKey(entity.getProcessDefinitionKey())
                .version(entity.getVersion())
                .resourceName(entity.getResourceName())
                .deployedAt(entity.getDeployedAt())
                .build();
    }
}
