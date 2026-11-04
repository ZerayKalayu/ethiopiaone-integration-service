package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class WorkflowWebMapper {

    private final FormDefinitionRepository formDefinitionRepository;
    private final CustomWfInstanceRepository customInstanceRepository;
    private final CitizenApplicationRepository citizenApplicationRepository;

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
                task.getCompletedAt(),
                task.getRequiredRole(),
                null,
                null
        );
    }

    /**
     * Detail rendering of a single task (GET /tasks/{key}): carries the linked
     * form schema and a read-only context map of the current process variables
     * plus the applicant's full name. Used only for the task detail read, not
     * for the open-tasks list.
     */
    public WorkflowTaskResponse toTaskDetailResponse(WorkflowTask task) {
        Map<String, Object> formSchema = formSchemaFor(task.getFormKey());
        Map<String, Object> context = contextFor(task.getProcessInstanceKey(), task.getBusinessKey());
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
                task.getCompletedAt(),
                task.getRequiredRole(),
                formSchema,
                context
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

    private Map<String, Object> formSchemaFor(String formKey) {
        if (formKey == null || formKey.isBlank()) {
            return Map.of();
        }
        return formDefinitionRepository.findPublishedForKey(formKey)
                .map(FormDefinition::fields)
                .filter(f -> f != null && !f.isEmpty())
                .orElse(Map.of());
    }

    private Map<String, Object> contextFor(Long instanceKey, String businessKey) {
        java.util.Map<String, Object> context = new java.util.LinkedHashMap<>();
        if (instanceKey != null) {
            customInstanceRepository.findById(instanceKey).ifPresent(instance -> {
                Map<String, Object> variables = instance.variables();
                if (variables != null) {
                    context.putAll(variables);
                }
            });
        }
        if (businessKey != null) {
            citizenApplicationRepository.findByApplicationNumber(businessKey).ifPresent(app -> {
                if (app.getApplicantInfo() != null && app.getApplicantInfo().fullName() != null) {
                    context.put("fullName", app.getApplicantInfo().fullName());
                }
            });
        }
        return Map.copyOf(context);
    }
}
