package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.WorkflowInstance;
import com.ethiopiaone.integration.infrastructure.persistence.entity.WorkflowInstanceJpaEntity;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class WorkflowInstancePersistenceMapper {

    public WorkflowInstanceJpaEntity toEntity(WorkflowInstance domain) {
        return WorkflowInstanceJpaEntity.builder()
                .id(domain.getId() != null ? domain.getId() : UUID.randomUUID())
                .processInstanceKey(domain.getProcessInstanceKey())
                .bpmnProcessId(domain.getBpmnProcessId())
                .processDefinitionKey(domain.getProcessDefinitionKey())
                .businessKey(domain.getBusinessKey())
                .correlationId(domain.getCorrelationId())
                .citizenApplicationId(domain.getCitizenApplicationId())
                .status(domain.getStatus())
                .variables(domain.getVariables())
                .startedAt(domain.getStartedAt())
                .endedAt(domain.getEndedAt())
                .build();
    }

    public WorkflowInstance toDomain(WorkflowInstanceJpaEntity entity) {
        return WorkflowInstance.builder()
                .id(entity.getId())
                .processInstanceKey(entity.getProcessInstanceKey())
                .bpmnProcessId(entity.getBpmnProcessId())
                .processDefinitionKey(entity.getProcessDefinitionKey())
                .businessKey(entity.getBusinessKey())
                .correlationId(entity.getCorrelationId())
                .citizenApplicationId(entity.getCitizenApplicationId())
                .status(entity.getStatus())
                .variables(entity.getVariables())
                .startedAt(entity.getStartedAt())
                .endedAt(entity.getEndedAt())
                .build();
    }
}
