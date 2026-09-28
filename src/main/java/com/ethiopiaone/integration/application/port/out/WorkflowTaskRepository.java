package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.WorkflowTask;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkflowTaskRepository {

    WorkflowTask save(WorkflowTask task);

    Optional<WorkflowTask> findById(UUID id);

    Optional<WorkflowTask> findByUserTaskKey(Long userTaskKey);

    Optional<WorkflowTask> findOpenByProcessInstanceAndElement(
            Long processInstanceKey,
            String elementId
    );

    List<WorkflowTask> findByBusinessKey(String businessKey);

    List<WorkflowTask> findOpenByBusinessKey(String businessKey);

    List<WorkflowTask> findOpenByProcessInstanceKey(Long processInstanceKey);

    List<WorkflowTask> findOpenByAssignee(String assignee);

    List<WorkflowTask> findOpenUnassigned();

    List<WorkflowTask> findAllOpen();
}
