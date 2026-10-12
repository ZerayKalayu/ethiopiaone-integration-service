package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowTaskRepository;
import com.ethiopiaone.integration.domain.enums.WorkflowInstanceStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.exception.WorkflowDefinitionNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.EngineUserTask;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.domain.model.StartedWorkflowInstance;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import com.ethiopiaone.integration.domain.model.WorkflowInstance;
import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.infrastructure.email.TaskNotificationService;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.AllowedTransition;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowDiagramResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowProgressResponse;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Correlates citizen applications with running Camunda process instances
 * and mirrors open engine user tasks into the local workflow_task table.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CitizenWorkflowOrchestrationService {

    private final WorkflowEngine workflowEngine;
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowInstanceRepository instanceRepository;
    private final WorkflowTaskRepository taskRepository;
    private final CitizenApplicationRepository citizenApplicationRepository;
    private final WorkflowTransitionService transitionService;
    private final WorkflowBindingService bindingService;
    private final WorkflowProperties workflowProperties;
    private final WorkflowWebMapper webMapper;
    private final TaskNotificationService taskNotificationService;
    private final FormSchemaService formSchemaService;
    private final CustomWorkflowEngineService customWorkflowEngineService;
    private final CustomWfDefinitionRepository customWfDefinitionRepository;

    /**
     * Resolves the BPMN process for the application, starts a new process
     * instance, persists the instance, mirrors open user tasks, and links
     * everything back onto the application.
     */
    @Transactional
    public CitizenApplication startWorkflowForApplication(CitizenApplication application) {
        // Resolve the bound process id for the application's service first. The
        // custom (Camunda-free) engine takes precedence when an active custom
        // definition matches that bound process id — even if no Camunda
        // workflow_definition row exists yet (custom definitions live in the
        // custom_wf_definition table, not in Camunda).
        Optional<ServiceWorkflowBinding> bindingOpt = bindingService.resolveBinding(application);
        if (bindingOpt.isEmpty()) {
            log.warn("No workflow binding for serviceId='{}' serviceCategory='{}'; " +
                            "application {} will be stored without a workflow instance",
                    application.getServiceId(), application.getServiceCategory(),
                    application.getApplicationNumber());
            return application;
        }
        String boundProcessId = bindingOpt.get().getBpmnProcessId();

        Optional<CustomWfDefinition> customDef =
                customWfDefinitionRepository.findLatestActive(boundProcessId);
        if (customDef.isPresent()) {
            // Schema-driven validation before starting the process instance.
            formSchemaService.validateServiceFormData(
                    boundProcessId,
                    application.getServiceId(),
                    application.getServiceCategory(),
                    application.getServiceType(),
                    application.getServiceFormData()
            );
            Map<String, Object> variables = buildProcessVariables(application, boundProcessId);
            Long packageId = bindingOpt.get().getPackageId();
            return startCustomWorkflowForApplication(application, customDef.get(), variables, packageId);
        }

        // No active custom-engine definition matched the bound process. The legacy
        // Camunda/Zeebe fallback below runs only while legacy-camunda-enabled is
        // true (the default). When disabled, the Malam engine is the only
        // orchestrator and the application is stored without a workflow instance.
        if (!workflowProperties.isLegacyCamundaEnabled()) {
            log.warn("No active custom workflow definition for bound process '{}'; " +
                            "legacy Camunda path disabled — application {} stored without a workflow instance",
                    boundProcessId, application.getApplicationNumber());
            return application;
        }

        WorkflowDefinition definition = bindingService.resolveDefinition(application)
                .orElse(null);

        if (definition == null) {
            log.warn("No workflow process for application {}; " +
                            "application will be stored without a workflow instance",
                    application.getApplicationNumber());
            return application;
        }

        // Schema-driven validation of the submitted service form data before
        // starting the process instance. Relaxed (no-op) when no schema is
        // configured for the service.
        formSchemaService.validateServiceFormData(
                boundProcessId,
                application.getServiceId(),
                application.getServiceCategory(),
                application.getServiceType(),
                application.getServiceFormData()
        );

        Map<String, Object> variables = buildProcessVariables(application, boundProcessId);

        StartedWorkflowInstance started = workflowEngine.startInstance(
                definition.getBpmnProcessId(),
                variables
        );

        WorkflowInstance instance = instanceRepository.save(
                WorkflowInstance.builder()
                        .processInstanceKey(started.processInstanceKey())
                        .bpmnProcessId(started.bpmnProcessId())
                        .processDefinitionKey(started.processDefinitionKey())
                        .businessKey(application.getApplicationNumber())
                        .correlationId(UUID.randomUUID())
                        .citizenApplicationId(application.getId())
                        .status(WorkflowInstanceStatus.ACTIVE)
                        .variables(variables)
                        .build()
        );

        List<WorkflowTask> openTasks = syncOpenTasks(instance);

        WorkflowTask currentTask = openTasks.isEmpty() ? null : openTasks.get(0);

        application.linkWorkflow(
                definition.getId(),
                instance.getId(),
                instance.getProcessDefinitionKey(),
                instance.getProcessInstanceKey(),
                instance.getBpmnProcessId(),
                currentTask != null ? currentTask.getId() : null,
                currentTask != null ? currentTask.getUserTaskKey() : null
        );

        return citizenApplicationRepository.save(application);
    }

    /**
     * Starts the application on the isolated custom (Camunda-free) engine and
     * links the returned custom instance key back onto the application.
     */
    @Transactional
    public CitizenApplication startCustomWorkflowForApplication(
            CitizenApplication application,
            CustomWfDefinition definition,
            Map<String, Object> variables,
            Long packageId) {
        CustomWfInstance instance = customWorkflowEngineService.startInstance(
                definition.id(),
                application.getApplicationNumber(),
                variables,
                packageId
        );

        application.linkCustomWorkflow(instance.instanceKey());
        return citizenApplicationRepository.save(application);
    }

    /**
     * Resolves the custom instance key for an application if it was started on
     * the custom engine (empty otherwise).
     */
    public Optional<String> resolveCustomInstanceKey(CitizenApplication application) {
        if (application.getCustomInstanceKey() != null) {
            return Optional.of(application.getCustomInstanceKey());
        }
        return Optional.empty();
    }

    /**
     * Mirrors the engine's open user tasks for the given instance into the
     * local workflow_task table (idempotent, keyed by userTaskKey).
     */
    @Transactional
    public List<WorkflowTask> syncOpenTasks(WorkflowInstance instance) {
        List<EngineUserTask> engineTasks =
                workflowEngine.findOpenUserTasks(instance.getProcessInstanceKey());

        for (EngineUserTask engineTask : engineTasks) {
            Optional<WorkflowTask> tracked = taskRepository.findByUserTaskKey(engineTask.key());
            WorkflowTaskState engineState = mapEngineState(engineTask.state());
            if (tracked.isEmpty()) {
                java.util.List<String> candidateGroups =
                        engineTask.candidateGroups() != null
                                ? engineTask.candidateGroups()
                                : java.util.List.of();
                WorkflowTask savedTask = taskRepository.save(
                        WorkflowTask.builder()
                                .userTaskKey(engineTask.key())
                                .processInstanceKey(engineTask.processInstanceKey())
                                .elementId(engineTask.elementId())
                                .taskName(workflowProperties.resolveTaskName(engineTask.elementId()))
                                .businessKey(instance.getBusinessKey())
                                .assignee(engineTask.assignee())
                                .candidateGroups(candidateGroups)
                                .requiredRole(workflowProperties.resolveTaskRole(
                                        engineTask.elementId(), candidateGroups))
                                .state(engineState)
                                .build()
                );

                if (savedTask.getAssignee() == null || savedTask.getAssignee().isBlank()) {
                    taskNotificationService.notifyRoleAssigned(
                            savedTask.getRequiredRole(),
                            savedTask.getTaskName(),
                            instance.getBusinessKey(),
                            null
                    );
                }
            } else if (engineTask.assignee() != null
                    && !engineTask.assignee().equals(tracked.get().getAssignee())) {
                WorkflowTask existing = tracked.get();
                taskRepository.save(
                        WorkflowTask.builder()
                                .id(existing.getId())
                                .userTaskKey(existing.getUserTaskKey())
                                .processInstanceKey(existing.getProcessInstanceKey())
                                .elementId(existing.getElementId())
                                .taskName(existing.getTaskName())
                                .businessKey(existing.getBusinessKey())
                                .assignee(engineTask.assignee())
                                .candidateGroups(existing.getCandidateGroups())
                                .requiredRole(existing.getRequiredRole())
                                .state(engineState)
                                .createdAt(existing.getCreatedAt())
                                .claimedAt(existing.getClaimedAt())
                                .build()
                );
            }
        }

        return taskRepository.findOpenByProcessInstanceKey(instance.getProcessInstanceKey());
    }

    @Transactional
    public List<WorkflowTask> syncOpenTasksForApplication(String applicationNumber) {
        Optional<WorkflowInstance> instance = instanceRepository.findByBusinessKey(applicationNumber);
        if (instance.isEmpty()) {
            // Custom-engine application: the custom engine owns its tasks and
            // there is no legacy workflow_task mirror to reconcile. Open tasks
            // are served live via the task facade (/tasks/open), so syncing is a
            // no-op rather than a WorkflowInstanceNotFoundException.
            log.debug("No legacy workflow instance for {}; skipping task mirror sync", applicationNumber);
            return List.of();
        }
        return syncOpenTasks(instance.get());
    }

    /**
     * Reconciles the local workflow_task mirror for one instance against the
     * engine. Upserts tasks seen on the engine (any state), and completes
     * locally open tasks that no longer exist on the engine. Self-heals the
     * mirror even when tasks were acted on outside this service.
     */
    @Transactional
    public List<WorkflowTask> reconcileInstance(WorkflowInstance instance) {
        List<EngineUserTask> engineTasks =
                workflowEngine.findAllUserTasks(instance.getProcessInstanceKey());

        for (EngineUserTask engineTask : engineTasks) {
            WorkflowTask tracked = taskRepository.findByUserTaskKey(engineTask.key()).orElse(null);
            WorkflowTaskState engineState = mapEngineState(engineTask.state());
            String taskName = workflowProperties.resolveTaskName(engineTask.elementId());

            if (tracked == null) {
                java.util.List<String> cands = engineTask.candidateGroups() != null
                        ? engineTask.candidateGroups()
                        : java.util.List.of();
                WorkflowTask newTask = taskRepository.save(WorkflowTask.builder()
                        .userTaskKey(engineTask.key())
                        .processInstanceKey(engineTask.processInstanceKey())
                        .elementId(engineTask.elementId())
                        .taskName(taskName)
                        .businessKey(instance.getBusinessKey())
                        .assignee(engineTask.assignee())
                        .candidateGroups(cands)
                        .requiredRole(workflowProperties.resolveTaskRole(
                                engineTask.elementId(), cands))
                        .state(engineState)
                        .completedAt(parseDate(engineTask.completionDate()))
                        .build());

                if (newTask.getAssignee() == null || newTask.getAssignee().isBlank()) {
                    taskNotificationService.notifyRoleAssigned(
                            newTask.getRequiredRole(),
                            newTask.getTaskName(),
                            instance.getBusinessKey(),
                            null
                    );
                }
                continue;
            }

            if (!tracked.getState().equals(engineState)
                    || !java.util.Objects.equals(tracked.getAssignee(), engineTask.assignee())) {
                taskRepository.save(copyWith(tracked)
                        .assignee(engineTask.assignee())
                        .state(engineState)
                        .completedAt(parseDate(engineTask.completionDate()))
                        .build());
            }
        }

        List<WorkflowTask> localOpen = taskRepository.findOpenByProcessInstanceKey(
                instance.getProcessInstanceKey());
        for (WorkflowTask open : localOpen) {
            boolean stillOnEngine = engineTasks.stream()
                    .anyMatch(t -> t.key() == open.getUserTaskKey());
            if (!stillOnEngine) {
                taskRepository.save(copyWith(open)
                        .state(WorkflowTaskState.COMPLETED)
                        .completedAt(open.getCompletedAt() != null
                                ? open.getCompletedAt()
                                : LocalDateTime.now())
                        .build());
            }
        }

        if (!engineTasks.isEmpty() && instance.getStatus() == WorkflowInstanceStatus.COMPLETED) {
            return reactivateInstance(instance);
        }

        if (!engineTasks.isEmpty()) {
            completeInstanceIfFinished(instance);
        } else if (hasMirroredTasks(instance)) {
            completeInstanceIfFinished(instance);
        }

        refreshApplicationCurrentTaskPointer(instance);
        return taskRepository.findOpenByProcessInstanceKey(instance.getProcessInstanceKey());
    }

    /**
     * Keeps the citizen application's current task pointer aligned with the
     * first open task of its workflow instance. Self-heals the case where the
     * submit-time sync raced with the engine (no task was visible yet), so the
     * pointer only gets corrected once the engine is reachable again.
     */
    private void refreshApplicationCurrentTaskPointer(WorkflowInstance instance) {
        if (instance.getCitizenApplicationId() == null) {
            return;
        }

        List<WorkflowTask> openTasks = taskRepository.findOpenByProcessInstanceKey(
                instance.getProcessInstanceKey());
        WorkflowTask current = openTasks.isEmpty() ? null : openTasks.get(0);
        Long expectedKey = current != null ? current.getUserTaskKey() : null;

        citizenApplicationRepository.findById(instance.getCitizenApplicationId())
                .filter(application -> !java.util.Objects.equals(
                        application.getCurrentUserTaskKey(), expectedKey))
                .ifPresent(application -> {
                    application.updateCurrentTask(
                            current != null ? current.getId() : null,
                            expectedKey
                    );
                    citizenApplicationRepository.save(application);
                });
    }

    /**
     * Re-activates an instance that was prematurely marked COMPLETED while the
     * engine still reports open user tasks (e.g. the engine query returned
     * empty for a brand-new instance due to indexing lag). Mirrors the open
     * tasks and re-links the current task onto the citizen application.
     */
    @Transactional
    public List<WorkflowTask> reactivateInstance(WorkflowInstance instance) {
        List<WorkflowTask> openTasks = syncOpenTasks(instance);
        if (openTasks.isEmpty()) {
            return openTasks;
        }

        instanceRepository.save(WorkflowInstance.builder()
                .id(instance.getId())
                .processInstanceKey(instance.getProcessInstanceKey())
                .bpmnProcessId(instance.getBpmnProcessId())
                .processDefinitionKey(instance.getProcessDefinitionKey())
                .businessKey(instance.getBusinessKey())
                .correlationId(instance.getCorrelationId())
                .citizenApplicationId(instance.getCitizenApplicationId())
                .status(WorkflowInstanceStatus.ACTIVE)
                .variables(instance.getVariables())
                .startedAt(instance.getStartedAt())
                .endedAt(null)
                .build());

        if (instance.getCitizenApplicationId() != null) {
            citizenApplicationRepository.findById(instance.getCitizenApplicationId())
                    .ifPresent(application -> {
                        WorkflowTask current = openTasks.get(0);
                        application.updateCurrentTask(current.getId(), current.getUserTaskKey());
                        citizenApplicationRepository.save(application);
                    });
        }

        return openTasks;
    }

    /**
     * True when the local mirror has previously tracked at least one task for
     * this instance. Used to distinguish "the process finished" from "the
     * engine query returned nothing yet for a brand-new instance".
     */
    private boolean hasMirroredTasks(WorkflowInstance instance) {
        return !taskRepository.findByBusinessKey(instance.getBusinessKey()).isEmpty();
    }

    private WorkflowTaskState mapEngineState(String engineState) {
        if (engineState == null) {
            return WorkflowTaskState.CREATED;
        }
        return switch (engineState.toUpperCase()) {
            case "COMPLETED" -> WorkflowTaskState.COMPLETED;
            case "ASSIGNED" -> WorkflowTaskState.ASSIGNED;
            case "CANCELED" -> WorkflowTaskState.CANCELED;
            default -> WorkflowTaskState.CREATED;
        };
    }

    private LocalDateTime parseDate(String iso) {
        if (iso == null || iso.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(iso);
        } catch (java.time.format.DateTimeParseException ex) {
            return null;
        }
    }

    private WorkflowTask.WorkflowTaskBuilder copyWith(WorkflowTask task) {
        return WorkflowTask.builder()
                .id(task.getId())
                .userTaskKey(task.getUserTaskKey())
                .processInstanceKey(task.getProcessInstanceKey())
                .elementId(task.getElementId())
                .taskName(task.getTaskName())
                .businessKey(task.getBusinessKey())
                .assignee(task.getAssignee())
                .requiredRole(task.getRequiredRole())
                .state(task.getState())
                .createdAt(task.getCreatedAt())
                .claimedAt(task.getClaimedAt())
                .completedAt(task.getCompletedAt());
    }

    /**
     * Marks the instance as completed when it no longer has open tasks.
     */
    @Transactional
    public WorkflowInstance completeInstanceIfFinished(WorkflowInstance instance) {
        if (instance.getStatus() == WorkflowInstanceStatus.COMPLETED) {
            return instance;
        }
        if (taskRepository.findOpenByProcessInstanceKey(instance.getProcessInstanceKey()).isEmpty()) {
            WorkflowInstance updated = WorkflowInstance.builder()
                    .id(instance.getId())
                    .processInstanceKey(instance.getProcessInstanceKey())
                    .bpmnProcessId(instance.getBpmnProcessId())
                    .processDefinitionKey(instance.getProcessDefinitionKey())
                    .businessKey(instance.getBusinessKey())
                    .correlationId(instance.getCorrelationId())
                    .citizenApplicationId(instance.getCitizenApplicationId())
                    .status(WorkflowInstanceStatus.COMPLETED)
                    .variables(instance.getVariables())
                    .startedAt(instance.getStartedAt())
                    .endedAt(LocalDateTime.now())
                    .build();
            return instanceRepository.save(updated);
        }
        return instance;
    }

    public WorkflowProgressResponse getWorkflowProgress(String applicationNumber) {
        CitizenApplication application = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));

        WorkflowDefinition definition = resolveDefinition(application);
        WorkflowInstance instance = resolveInstance(application);
        List<WorkflowTask> tasks = taskRepository.findByBusinessKey(applicationNumber);
        List<AllowedTransition> transitions =
                transitionService.getAllowedTransitions(
                        application.getApplicationStatus(),
                        application.getCurrentWorkflowStep()
                );

        return new WorkflowProgressResponse(
                application.getApplicationNumber(),
                application.getApplicationStatus(),
                application.getCurrentWorkflowStep(),
                application.getCurrentWorkflowOutcome(),
                definition != null ? webMapper.toDefinitionResponse(definition) : null,
                instance != null ? webMapper.toInstanceResponse(instance) : null,
                webMapper.toTaskResponses(tasks),
                transitions
        );
    }

    public WorkflowDiagramResponse getWorkflowDiagram(String applicationNumber) {
        CitizenApplication application = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));

        WorkflowDefinition definition = resolveDefinition(application);
        WorkflowInstance instance = resolveInstance(application);

        String bpmnXml = null;
        String bpmnProcessId = null;
        Long processInstanceKey = null;

        if (definition != null) {
            bpmnProcessId = definition.getBpmnProcessId();
            try {
                org.springframework.core.io.Resource resource =
                        new org.springframework.core.io.ClassPathResource(definition.getResourceName());
                bpmnXml = new String(resource.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (Exception e) {
                log.warn("Failed to load BPMN resource '{}': {}", definition.getResourceName(), e.getMessage());
            }
        }

        List<WorkflowTask> tasks = instance != null
                ? taskRepository.findByBusinessKey(applicationNumber)
                : List.of();

        List<WorkflowDiagramResponse.TaskState> taskStates = tasks.stream()
                .map(t -> new WorkflowDiagramResponse.TaskState(
                        t.getElementId(),
                        t.getTaskName(),
                        t.getState() != null ? t.getState().name() : "UNKNOWN",
                        t.getAssignee()
                ))
                .toList();

        if (instance != null) {
            processInstanceKey = instance.getProcessInstanceKey();
        }

        return new WorkflowDiagramResponse(
                bpmnXml,
                bpmnProcessId,
                processInstanceKey,
                taskStates
        );
    }

    private WorkflowDefinition resolveDefinition(CitizenApplication application) {
        if (application.getWorkflowDefinitionId() != null) {
            Optional<WorkflowDefinition> byId = definitionRepository
                    .findById(application.getWorkflowDefinitionId());
            if (byId.isPresent()) {
                return byId.get();
            }
        }
        return bindingService.resolveDefinition(application).orElse(null);
    }

    private WorkflowInstance resolveInstance(CitizenApplication application) {
        if (application.getProcessInstanceKey() != null) {
            Optional<WorkflowInstance> byKey = instanceRepository
                    .findByProcessInstanceKey(application.getProcessInstanceKey());
            if (byKey.isPresent()) {
                return byKey.get();
            }
        }
        if (application.getId() != null) {
            Optional<WorkflowInstance> byApp = instanceRepository
                    .findByCitizenApplicationId(application.getId());
            if (byApp.isPresent()) {
                return byApp.get();
            }
        }
        return null;
    }

    private Map<String, Object> buildProcessVariables(CitizenApplication application, String bpmnProcessId) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("applicationNumber", application.getApplicationNumber());
        if (application.getApplicationId() != null) {
            variables.put("applicationId", application.getApplicationId().toString());
        }
        variables.put("serviceName", application.getServiceName());
        variables.put("serviceCategory", application.getServiceCategory());
        if (application.getServiceType() != null) {
            variables.put("serviceType", application.getServiceType());
        }
        if (application.getSubmittedAt() != null) {
            variables.put("submittedAt", application.getSubmittedAt().toString());
        }

        if (application.getApplicantInfo() != null) {
            variables.put("fullName", application.getApplicantInfo().fullName());
            variables.put("email", application.getApplicantInfo().email());
            variables.put("phoneNumber", application.getApplicantInfo().phoneNumber());
        }

        // Schema-driven expansion: validated service form data is expanded into
        // typed process variables per the service catalog's form schema /
        // variable mapping, instead of a raw dump under a single "formData" key.
        Map<String, Object> serviceVars = formSchemaService.buildServiceVariables(
                bpmnProcessId,
                application.getServiceId(),
                application.getServiceCategory(),
                application.getServiceType(),
                application.getServiceFormData()
        );
        variables.putAll(serviceVars);

        // Backward-compatible raw payload for services/workflows that consume
        // the full form as a single variable (non-schema services).
        if (application.getServiceFormData() != null) {
            variables.put("formData", new ArrayList<>(List.of(application.getServiceFormData())));
        }

        return variables;
    }
}
