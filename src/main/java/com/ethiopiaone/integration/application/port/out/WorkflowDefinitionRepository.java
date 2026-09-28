package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.WorkflowDefinition;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkflowDefinitionRepository {

    WorkflowDefinition save(WorkflowDefinition definition);

    Optional<WorkflowDefinition> findById(UUID id);

    Optional<WorkflowDefinition> findLatestByBpmnProcessId(String bpmnProcessId);

    Optional<WorkflowDefinition> findByProcessDefinitionKey(Long processDefinitionKey);

    List<WorkflowDefinition> findAll();
}
