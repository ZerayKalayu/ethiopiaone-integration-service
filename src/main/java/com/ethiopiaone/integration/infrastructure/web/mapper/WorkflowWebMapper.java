package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.StartedWorkflowInstance;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import com.ethiopiaone.integration.domain.model.WorkflowInstance;
import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.StartWorkflowInstanceResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowDefinitionResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowInstanceResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskWorklistResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class WorkflowWebMapper {

    public WorkflowDefinitionResponse toDefinitionResponse(WorkflowDefinition definition) {
        return new WorkflowDefinitionResponse(
                definition.getId(),
                definition.getBpmnProcessId(),
                definition.getProcessDefinitionKey(),
                definition.getVersion(),
                definition.getResourceName(),
                definition.getDeployedAt()
        );
    }

    public List<WorkflowDefinitionResponse> toDefinitionResponses(List<WorkflowDefinition> definitions) {
        return definitions.stream().map(this::toDefinitionResponse).toList();
    }

    public StartWorkflowInstanceResponse toStartResponse(StartedWorkflowInstance started) {
        return new StartWorkflowInstanceResponse(
                started.processInstanceKey(),
                started.processDefinitionKey(),
                started.bpmnProcessId(),
                started.version()
        );
    }

    public WorkflowInstanceResponse toInstanceResponse(WorkflowInstance instance) {
        return new WorkflowInstanceResponse(
                instance.getId(),
                instance.getProcessInstanceKey(),
                instance.getBpmnProcessId(),
                instance.getProcessDefinitionKey(),
                instance.getBusinessKey(),
                instance.getStatus(),
                instance.getStartedAt(),
                instance.getEndedAt()
        );
    }

    public List<WorkflowInstanceResponse> toInstanceResponses(List<WorkflowInstance> instances) {
        return instances.stream().map(this::toInstanceResponse).toList();
    }

    public WorkflowTaskResponse toTaskResponse(WorkflowTask task) {
        return new WorkflowTaskResponse(
                task.getId(),
                task.getUserTaskKey(),
                task.getElementId(),
                task.getTaskName(),
                task.getBusinessKey(),
                task.getAssignee(),
                task.getState(),
                task.getCreatedAt(),
                task.getClaimedAt(),
                task.getCompletedAt()
        );
    }

    public List<WorkflowTaskResponse> toTaskResponses(List<WorkflowTask> tasks) {
        return tasks.stream().map(this::toTaskResponse).toList();
    }

    public WorkflowTaskWorklistResponse toWorklistResponse(
            WorkflowTask task,
            CitizenApplication application
    ) {
        return new WorkflowTaskWorklistResponse(
                task.getId(),
                task.getUserTaskKey(),
                task.getProcessInstanceKey(),
                task.getElementId(),
                task.getTaskName(),
                task.getBusinessKey(),
                task.getAssignee(),
                task.getRequiredRole(),
                task.getState(),
                task.getCreatedAt(),
                task.getClaimedAt(),
                application != null ? application.getServiceName() : null,
                application != null ? application.getServiceCategory() : null,
                application != null && application.getApplicantInfo() != null
                        ? application.getApplicantInfo().fullName() : null,
                application != null ? application.getApplicationStatus() : null,
                "CAMUNDA",
                null
        );
    }

    public List<WorkflowTaskWorklistResponse> toWorklistResponses(
            List<WorkflowTask> tasks,
            java.util.Map<String, CitizenApplication> applicationsByNumber
    ) {
        return tasks.stream()
                .map(t -> toWorklistResponse(t, applicationsByNumber.get(t.getBusinessKey())))
                .toList();
    }
}
