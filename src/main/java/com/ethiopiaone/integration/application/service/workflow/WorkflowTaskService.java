package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowTaskRepository;
import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.domain.enums.WorkflowInstanceStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.exception.DuplicateWorkflowStateException;
import com.ethiopiaone.integration.domain.exception.InsufficientWorkflowRoleException;
import com.ethiopiaone.integration.domain.exception.WorkflowInstanceNotFoundException;
import com.ethiopiaone.integration.domain.exception.WorkflowTaskNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.EngineIncident;
import com.ethiopiaone.integration.domain.model.WorkflowInstance;
import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.AllowedTransition;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowAction;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskWorklistResponse;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowTaskService {

    private final WorkflowEngine workflowEngine;
    private final WorkflowTaskRepository taskRepository;
    private final WorkflowInstanceRepository instanceRepository;
    private final CitizenApplicationRepository citizenApplicationRepository;
    private final CitizenApplicationService citizenApplicationService;
    private final CitizenWorkflowOrchestrationService orchestrationService;
    private final WorkflowTransitionService transitionService;
    private final WorkflowProperties workflowProperties;
    private final WorkflowWebMapper webMapper;
    private final TaskNoteService taskNoteService;
    private final com.ethiopiaone.integration.infrastructure.email.TaskNotificationService taskNotificationService;
    private final com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository customTaskRepository;
    private final com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository customInstanceRepository;
    private final com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService customEngine;
    private final CustomWorkflowDomainAdvancementService customWorkflowDomainAdvancementService;

    public List<WorkflowTask> getOpenTasks() {
        List<WorkflowTask> tasks = new java.util.ArrayList<>(taskRepository.findAllOpen());
        customTaskRepository.findOpen().stream().map(this::toEphemeralTask).forEach(tasks::add);
        return tasks;
    }

    /**
     * Worklist for the officials' boards. Filters open (CREATED) tasks by
     * assignee and/or applicationNumber and enriches them with the business
     * context of the related citizen application.
     */
    public List<WorkflowTaskWorklistResponse> getWorklist(
            String assignee,
            String applicationNumber,
            String username
    ) {
        List<WorkflowTask> tasks;
        boolean hasNumber = applicationNumber != null && !applicationNumber.isBlank();
        boolean hasAssignee = assignee != null && !assignee.isBlank();

        if (hasNumber) {
            tasks = taskRepository.findOpenByBusinessKey(applicationNumber);
            if (hasAssignee) {
                tasks = tasks.stream()
                        .filter(t -> assignee.equals(t.getAssignee()))
                        .toList();
            }
        } else if (hasAssignee) {
            tasks = taskRepository.findOpenByAssignee(assignee);
        } else {
            tasks = taskRepository.findAllOpen();
        }

        java.util.Map<String, CitizenApplication> applicationsByNumber =
                citizenApplicationRepository
                        .findByApplicationNumberIn(
                                tasks.stream()
                                        .map(WorkflowTask::getBusinessKey)
                                        .distinct()
                                        .toList()
                        )
                        .stream()
                        .collect(java.util.stream.Collectors.toMap(
                                CitizenApplication::getApplicationNumber,
                                a -> a
                        ));

        List<WorkflowTaskWorklistResponse> responses =
                new java.util.ArrayList<>(webMapper.toWorklistResponses(tasks, applicationsByNumber));

        responses.addAll(customWorklistResponses(assignee, applicationNumber, username));

        if (username != null && !username.isBlank()
                && !workflowProperties.isSuperAdmin(username)) {
            java.util.Set<String> userRoles = workflowProperties.getUserWorkflowRoles(username);
            responses = new java.util.ArrayList<>(responses.stream()
                    .filter(r -> canActOnWorklistResponse(r, userRoles))
                    .toList());
        }

        responses.sort(java.util.Comparator.comparing(
                WorkflowTaskWorklistResponse::createdAt, java.util.Comparator.nullsLast(
                        java.util.Comparator.reverseOrder())));

        return responses;
    }

    private List<WorkflowTaskWorklistResponse> customWorklistResponses(
            String assignee,
            String applicationNumber,
            String username
    ) {
        List<com.ethiopiaone.integration.customwf.domain.model.CustomWfTask> customTasks =
                customTaskRepository.findOpen();
        if (customTasks.isEmpty()) {
            return List.of();
        }

        boolean hasNumber = applicationNumber != null && !applicationNumber.isBlank();
        boolean hasAssignee = assignee != null && !assignee.isBlank();

        List<com.ethiopiaone.integration.customwf.domain.model.CustomWfTask> filtered = customTasks.stream()
                .filter(t -> {
                    CustomWfInstance instance = customInstanceRepository.findById(t.instanceId()).orElse(null);
                    if (instance == null) {
                        return false;
                    }
                    if (hasNumber && (instance.businessKey() == null
                            || !applicationNumber.equals(instance.businessKey()))) {
                        return false;
                    }
                    if (hasAssignee && !assignee.equals(t.assignee())) {
                        return false;
                    }
                    return true;
                })
                .toList();

        if (filtered.isEmpty()) {
            return List.of();
        }

        List<Long> instanceIds = filtered.stream()
                .map(com.ethiopiaone.integration.customwf.domain.model.CustomWfTask::instanceId)
                .distinct()
                .toList();

        java.util.Map<Long, String> businessKeyByInstance = new java.util.HashMap<>();
        for (Long id : instanceIds) {
            customInstanceRepository.findById(id).ifPresent(i -> businessKeyByInstance.put(id, i.businessKey()));
        }

        java.util.Map<String, CitizenApplication> appsByNumber = citizenApplicationRepository
                .findByApplicationNumberIn(
                        businessKeyByInstance.values().stream().filter(java.util.Objects::nonNull).distinct().toList()
                )
                .stream()
                .collect(java.util.stream.Collectors.toMap(
                        CitizenApplication::getApplicationNumber, a -> a
                ));

        List<WorkflowTaskWorklistResponse> out = new java.util.ArrayList<>();
        for (com.ethiopiaone.integration.customwf.domain.model.CustomWfTask t : filtered) {
            String businessKey = businessKeyByInstance.get(t.instanceId());
            CitizenApplication app = businessKey != null ? appsByNumber.get(businessKey) : null;
            CustomWfInstance instance = customInstanceRepository.findById(t.instanceId()).orElse(null);
            String instanceKey = instance != null ? instance.instanceKey() : null;
            out.add(toCustomWorklistResponse(t, businessKey, app, instanceKey));
        }
        return out;
    }

    private WorkflowTaskWorklistResponse toCustomWorklistResponse(
            com.ethiopiaone.integration.customwf.domain.model.CustomWfTask t,
            String businessKey,
            CitizenApplication app,
            String instanceKey
    ) {
        String candidateGroups = t.candidateGroups();
        String requiredRole = splitFirst(candidateGroups);
        return new WorkflowTaskWorklistResponse(
                java.util.UUID.randomUUID(),
                t.id(),
                t.instanceId(),
                t.elementId(),
                t.taskName(),
                businessKey,
                t.assignee(),
                requiredRole,
                com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState.ASSIGNED.equals(t.state())
                        ? WorkflowTaskState.ASSIGNED : WorkflowTaskState.CREATED,
                t.createdAt(),
                t.claimedAt(),
                app != null ? app.getServiceName() : null,
                app != null ? app.getServiceCategory() : null,
                app != null && app.getApplicantInfo() != null ? app.getApplicantInfo().fullName() : null,
                app != null ? app.getApplicationStatus() : null,
                "CUSTOM",
                instanceKey
        );
    }

    private String splitFirst(String candidateGroups) {
        if (candidateGroups == null || candidateGroups.isBlank()) {
            return null;
        }
        return candidateGroups.split(",")[0].trim();
    }

    private boolean canActOnWorklistResponse(
            WorkflowTaskWorklistResponse r,
            java.util.Set<String> userRoles
    ) {
        String group = r.requiredRole() != null ? r.requiredRole() : r.engineType();
        if (group == null || group.isBlank()) {
            return true;
        }
        return userRoles.contains(group);
    }

    private boolean canActOnTask(WorkflowTask task, java.util.Set<String> userRoles) {
        java.util.List<String> any = task.getCandidateGroups() != null
                ? task.getCandidateGroups()
                : (task.getRequiredRole() != null
                        ? java.util.List.of(task.getRequiredRole())
                        : java.util.List.of());
        if (any.isEmpty()) {
            return true;
        }
        return any.stream().anyMatch(userRoles::contains);
    }

    public List<WorkflowTask> getOpenTasksForApplication(String applicationNumber) {
        List<WorkflowTask> tasks =
                new java.util.ArrayList<>(taskRepository.findOpenByBusinessKey(applicationNumber));
        customTaskRepository.findOpen().stream()
                .filter(t -> applicationNumber.equals(businessKeyForTask(t)))
                .map(this::toEphemeralTask)
                .forEach(tasks::add);
        return tasks;
    }

    /**
     * Looks up a task by its key in the legacy engine mirror first, then in the
     * custom engine. Custom tasks are returned as ephemeral (unsaved) domain
     * tasks mapped from the custom-engine row; the legacy mirror is never
     * written for custom-engine tasks.
     */
    public WorkflowTask getTaskByKey(long userTaskKey) {
        return taskRepository.findByUserTaskKey(userTaskKey)
                .or(() -> customTaskRepository.findById(userTaskKey).map(this::toEphemeralTask))
                .orElseThrow(() -> new WorkflowTaskNotFoundException(userTaskKey));
    }

    public List<WorkflowTask> getOpenTasksForProcessInstance(long processInstanceKey) {
        return taskRepository.findOpenByProcessInstanceKey(processInstanceKey);
    }

    public List<WorkflowTask> getTasksForApplication(String applicationNumber) {
        return taskRepository.findByBusinessKey(applicationNumber);
    }

    @Transactional
    public WorkflowTask claimTask(long userTaskKey, String assignee, String changedBy) {
        Optional<WorkflowTask> legacy = taskRepository.findByUserTaskKey(userTaskKey);
        if (legacy.isPresent()) {
            WorkflowTask task = legacy.get();
            enforceRole(task, changedBy != null ? changedBy : assignee);
            return claimTaskInternal(task, assignee);
        }

        com.ethiopiaone.integration.customwf.domain.model.CustomWfTask customTask =
                customTaskRepository.findById(userTaskKey)
                        .orElseThrow(() -> new WorkflowTaskNotFoundException(userTaskKey));
        enforceRole(toEphemeralTask(customTask), changedBy != null ? changedBy : assignee);
        return toEphemeralTask(customEngine.claimTask(userTaskKey, assignee));
    }

    @Transactional
    public WorkflowTask completeTask(long userTaskKey, Map<String, Object> variables, String changedBy) {
        Optional<WorkflowTask> legacy = taskRepository.findByUserTaskKey(userTaskKey);
        if (legacy.isPresent()) {
            WorkflowTask task = legacy.get();
            String actor = changedBy != null && !changedBy.isBlank()
                    ? changedBy
                    : task.getAssignee();
            if (actor != null && !actor.isBlank()) {
                enforceRole(task, actor);
            }
            Map<String, Object> enriched = ensureGatewayVariables(task.getElementId(), variables);
            WorkflowTask completed = completeTaskInternal(task, enriched);
            advanceDomainIfAllowed(
                    task.getBusinessKey(),
                    task.getElementId(),
                    task.getCandidateGroups(),
                    actor,
                    null,
                    enriched
            );
            return completed;
        }

        com.ethiopiaone.integration.customwf.domain.model.CustomWfTask customTask =
                customTaskRepository.findById(userTaskKey)
                        .orElseThrow(() -> new WorkflowTaskNotFoundException(userTaskKey));
        String actor = changedBy != null && !changedBy.isBlank()
                ? changedBy
                : customTask.assignee();
        if (actor != null && !actor.isBlank()) {
            enforceRole(toEphemeralTask(customTask), actor);
        }
        customEngine.completeTask(userTaskKey, variables);
        // Engine-agnostic domain bridge: the custom engine moves its own token,
        // so mirror the legacy advanceDomainIfAllowed path to keep the citizen
        // application status and task notes in step (same pattern as
        // citizenResubmit and CustomWorkflowController.completeTask).
        advanceCustomDomain(
                businessKeyForTask(customTask),
                customTask.elementId(),
                customTask.candidateGroups(),
                actor,
                variables);
        return toEphemeralTask(customTaskRepository.findById(userTaskKey).orElse(customTask));
    }

    @Transactional
    public WorkflowTask claimTaskByElementId(
            String applicationNumber,
            String elementId,
            String assignee,
            String changedBy
    ) {
        WorkflowTask legacyTask = findOpenLegacyTask(applicationNumber, elementId).orElse(null);
        if (legacyTask != null) {
            enforceRole(legacyTask, changedBy != null ? changedBy : assignee);
            return claimTaskInternal(legacyTask, assignee);
        }

        com.ethiopiaone.integration.customwf.domain.model.CustomWfTask customTask =
                findOpenCustomTask(applicationNumber, elementId)
                        .orElseThrow(() -> new WorkflowTaskNotFoundException(null, elementId));
        enforceRole(toEphemeralTask(customTask), changedBy != null ? changedBy : assignee);
        return toEphemeralTask(customEngine.claimTask(customTask.id(), assignee));
    }

    @Transactional
    public WorkflowTask completeTaskByElementId(
            String applicationNumber,
            String elementId,
            Map<String, Object> variables,
            String changedBy,
            String comment,
            String decision,
            String correctionReason
    ) {
        WorkflowTask legacyTask = findOpenLegacyTask(applicationNumber, elementId).orElse(null);
        if (legacyTask != null) {
            return completeLegacyTaskByElement(
                    legacyTask, variables, changedBy, comment, decision, correctionReason);
        }

        com.ethiopiaone.integration.customwf.domain.model.CustomWfTask customTask =
                findOpenCustomTask(applicationNumber, elementId)
                        .orElseThrow(() -> new WorkflowTaskNotFoundException(null, elementId));
        if (changedBy != null && !changedBy.isBlank()) {
            enforceRole(toEphemeralTask(customTask), changedBy);
        }
        customEngine.completeTask(customTask.id(), variables);
        // Engine-agnostic domain bridge (see completeTask): the custom engine has
        // already advanced its token; carry the officer's comment / correction
        // reason into the bridge variables so the application status and notes
        // stay in step with the engine.
        advanceCustomDomain(
                applicationNumber,
                customTask.elementId(),
                customTask.candidateGroups(),
                changedBy,
                mergeNotesIntoVariables(variables, comment, correctionReason));
        return toEphemeralTask(customTaskRepository.findById(customTask.id()).orElse(customTask));
    }

    private WorkflowTask completeLegacyTaskByElement(
            WorkflowTask task,
            Map<String, Object> variables,
            String changedBy,
            String comment,
            String decision,
            String correctionReason
    ) {
        if (changedBy != null && !changedBy.isBlank()) {
            enforceRole(task, changedBy);
        }

        if ("RETURN_FOR_CORRECTION".equalsIgnoreCase(decision)) {
            return completeForCorrection(task, variables, changedBy, correctionReason);
        }

        if ("REJECT".equalsIgnoreCase(decision)) {
            return completeForRejection(task, variables, changedBy, comment);
        }

        Map<String, Object> enriched = ensureGatewayVariables(task.getElementId(), variables);
        WorkflowTask completed = completeTaskInternal(task, enriched);
        advanceDomainIfAllowed(
                task.getBusinessKey(),
                task.getElementId(),
                task.getCandidateGroups(),
                changedBy,
                comment,
                enriched);
        return completed;
    }

    /**
     * Terminal rejection by an officer. Flips the element's rejection variable
     * (the engine still walks through the BPMN correction loop) but marks the
     * loop to end in rejection (rejectPermanently=true), moves the application
     * to REJECTED and records a SYSTEM note so the thread documents the
     * outcome regardless of what happens on the engine.
     */
    private WorkflowTask completeForRejection(
            WorkflowTask task,
            Map<String, Object> variables,
            String changedBy,
            String comment
    ) {
        String actor = changedBy != null && !changedBy.isBlank()
                ? changedBy
                : task.getAssignee();

        String rejectionVar = rejectionVariableForElement(task.getElementId());
        String gatewayTarget = returnGatewayTargetForElement(task.getElementId());

        Map<String, Object> enriched = new java.util.LinkedHashMap<>(
                variables != null ? variables : java.util.Map.of()
        );
        enriched.put(rejectionVar, false);
        enriched.put("rejectPermanently", true);
        enriched.put("returnTo", gatewayTarget);

        citizenApplicationRepository.findByApplicationNumber(task.getBusinessKey())
                .ifPresent(app -> {
                    app.changeStatus(
                            com.ethiopiaone.integration.domain.enums.ApplicationStatus.REJECTED,
                            com.ethiopiaone.integration.domain.enums.WorkflowStep.SUBMISSION,
                            com.ethiopiaone.integration.domain.enums.WorkflowOutcome.REJECTED,
                            app.getAssignedAgency(),
                            app.getAssignedRole(),
                            app.getAssignedOfficer(),
                            comment != null && !comment.isBlank()
                                    ? comment : "Application rejected"
                    );
                    citizenApplicationRepository.save(app);
                });

        WorkflowTask completed = completeTaskInternal(task, enriched);

        log.info("Application {} terminally rejected by {}", task.getBusinessKey(), actor);
        return completed;
    }

    /**
     * Handles an officer's decision to send the application back to the
     * citizen for correction. Flips the element's rejection variable so the
     * engine routes into the BPMN correction loop (Citizen_Resubmit), records
     * a CORRECTION_REQUEST note, and moves the application to
     * INFORMATION_REQUESTED. The ordinary terminal-reject transition is NOT
     * applied here.
     */
    private WorkflowTask completeForCorrection(
            WorkflowTask task,
            Map<String, Object> variables,
            String changedBy,
            String correctionReason
    ) {
        String actor = changedBy != null && !changedBy.isBlank()
                ? changedBy
                : task.getAssignee();

        String rejectionVar = rejectionVariableForElement(task.getElementId());
        String returnStep = returnStepForElement(task.getElementId());
        String gatewayTarget = returnGatewayTargetForElement(task.getElementId());

        // Graceful terminal fallback: once the correction cap is reached the
        // officer's "return for correction" decision degrades into a terminal
        // rejection instead of throwing mid-transaction and leaving the task
        // incomplete (recordCorrectionRequest would otherwise throw).
        CitizenApplication existing = citizenApplicationRepository
                .findByApplicationNumber(task.getBusinessKey())
                .orElse(null);
        if (existing != null
                && existing.currentCorrectionCount() >= TaskNoteService.MAX_CORRECTION_RETURNS) {
            log.warn("Application {} has reached the max of {} correction returns; "
                            + "forcing terminal rejection by {}",
                    task.getBusinessKey(), TaskNoteService.MAX_CORRECTION_RETURNS, actor);
            return completeForRejection(task, variables, changedBy,
                    "Maximum correction returns reached (" + TaskNoteService.MAX_CORRECTION_RETURNS
                            + "); application rejected.");
        }

        Map<String, Object> enriched = new java.util.LinkedHashMap<>(
                variables != null ? variables : java.util.Map.of()
        );
        enriched.put(rejectionVar, false);
        enriched.put("returnTo", gatewayTarget);

        com.ethiopiaone.integration.domain.enums.WorkflowStep returnStepEnum =
                com.ethiopiaone.integration.domain.enums.WorkflowStep.valueOf(returnStep);

        taskNoteService.recordCorrectionRequest(
                task.getBusinessKey(),
                task.getId(),
                actor,
                workflowProperties.resolveTaskRole(task.getElementId(), task.getCandidateGroups()),
                correctionReason != null && !correctionReason.isBlank()
                        ? correctionReason : "Information or document correction required",
                returnStepEnum
        );

        citizenApplicationRepository.findByApplicationNumber(task.getBusinessKey())
                .ifPresent(app -> taskNotificationService.notifyCorrectionRequested(
                        task.getBusinessKey(),
                        correctionReason,
                        gatewayTarget,
                        app.currentCorrectionCount(),
                        TaskNoteService.MAX_CORRECTION_RETURNS
                ));

        WorkflowTask completed = completeTaskInternal(task, enriched);

        log.info("Application {} returned for correction by {} to step {}",
                task.getBusinessKey(), actor, gatewayTarget);

        return completed;
    }

    private String rejectionVariableForElement(String elementId) {
        return switch (elementId) {
            case "Activity_0pay001" -> "paymentValid";
            case "Activity_0l9am06" -> "approved";
            default -> "docValid";
        };
    }

    private String returnStepForElement(String elementId) {
        return switch (elementId) {
            case "Activity_0pay001" -> "PAYMENT";
            case "Activity_0l9am06" -> "SUPERVISOR_REVIEW";
            default -> "DOCUMENT_VERIFICATION";
        };
    }

    private String returnGatewayTargetForElement(String elementId) {
        return switch (elementId) {
            case "Activity_0pay001" -> "PAYMENT";
            case "Activity_0l9am06" -> "SUPERVISOR";
            default -> "REVIEW";
        };
    }

    /**
     * Citizen resubmission. Completes the engine's Citizen_Resubmit task with
     * rejectPermanently=false and the target return step so the BPMN returns
     * the instance to the originating review task. Records a RESUBMISSION note
     * and clears the pending correction state on the application.
     *
     * @param returnTo one of REVIEW / PAYMENT / SUPERVISOR (BPMN gateway), or
     *                 the enum name; supplied by the client, falling back to
     *                 REVIEW.
     */
    @Transactional
    public WorkflowTask citizenResubmit(
            String applicationNumber,
            String username,
            String returnTo,
            String message
    ) {
        enforceResubmittable(applicationNumber);

        String gatewayTarget = normalizeReturnTarget(returnTo);

        Map<String, Object> variables = new java.util.LinkedHashMap<>();
        variables.put("rejectPermanently", false);
        variables.put("returnTo", gatewayTarget);

        WorkflowTask legacyTask = findOpenLegacyTask(applicationNumber, "Citizen_Resubmit").orElse(null);
        if (legacyTask != null) {
            taskNoteService.recordResubmission(
                    applicationNumber,
                    username,
                    message,
                    resubmitTargetStep(gatewayTarget)
            );

            WorkflowTask completed = completeTaskInternal(legacyTask, variables);

            log.info("Application {} resubmitted by {} returning to {}",
                    applicationNumber, username, gatewayTarget);

            return completed;
        }

        com.ethiopiaone.integration.customwf.domain.model.CustomWfTask customTask =
                findOpenCustomTask(applicationNumber, "Citizen_Resubmit")
                        .orElseThrow(() -> new WorkflowTaskNotFoundException(null, "Citizen_Resubmit"));

        customEngine.completeTask(customTask.id(), variables);

        // The custom engine owns the domain bridge: this records the
        // RESUBMISSION note and returns the application to UNDER_REVIEW.
        customWorkflowDomainAdvancementService.advanceAfterCompletion(
                applicationNumber,
                "Citizen_Resubmit",
                customTask.candidateGroups(),
                username,
                variables
        );

        log.info("Application {} resubmitted by {} returning to {} (custom engine)",
                applicationNumber, username, gatewayTarget);

        return toEphemeralTask(customTaskRepository.findById(customTask.id()).orElse(customTask));
    }

    private com.ethiopiaone.integration.domain.enums.WorkflowStep resubmitTargetStep(String gatewayTarget) {
        return switch (gatewayTarget) {
            case "PAYMENT" -> com.ethiopiaone.integration.domain.enums.WorkflowStep.PAYMENT;
            case "SUPERVISOR" -> com.ethiopiaone.integration.domain.enums.WorkflowStep.SUPERVISOR_REVIEW;
            default -> com.ethiopiaone.integration.domain.enums.WorkflowStep.DOCUMENT_VERIFICATION;
        };
    }

    private String normalizeReturnTarget(String returnTo) {
        if (returnTo == null || returnTo.isBlank()) {
            return "REVIEW";
        }
        String upper = returnTo.toUpperCase();
        if (upper.startsWith("PAYMENT")) {
            return "PAYMENT";
        }
        if (upper.startsWith("SUPER")) {
            return "SUPERVISOR";
        }
        return "REVIEW";
    }

    /**
     * Guards the citizen resubmission endpoint against resubmitting
     * applications that are no longer awaiting correction. Only applications
     * in INFORMATION_REQUESTED may be resubmitted; a terminally REJECTED
     * (or APPROVED / COMPLETED) application must not be resurrected.
     */
    private void enforceResubmittable(String applicationNumber) {
        CitizenApplication application = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));

        if (application.getApplicationStatus()
                != com.ethiopiaone.integration.domain.enums.ApplicationStatus.INFORMATION_REQUESTED) {
            throw new IllegalStateException(
                    "Application " + applicationNumber
                            + " is in state " + application.getApplicationStatus()
                            + " and cannot be resubmitted. Only applications awaiting correction"
                            + " (INFORMATION_REQUESTED) can be resubmitted.");
        }
    }

    // --- shared internals: single place each side effect happens ---

    /**
     * Returns active incidents for a process instance.
     */
    public List<EngineIncident> getIncidents(long processInstanceKey) {
        return workflowEngine.getIncidents(processInstanceKey);
    }

    /**
     * Adopts an orphaned engine process instance into the local mirror.
     * Creates the workflow_instance and syncs open tasks so they appear in
     * the worklist. Ignores instances that are already tracked.
     */
    @Transactional
    public WorkflowInstance adoptInstance(long processInstanceKey) {
        Optional<WorkflowInstance> existing =
                instanceRepository.findByProcessInstanceKey(processInstanceKey);
        if (existing.isPresent()) {
            log.info("Instance {} already tracked locally", processInstanceKey);
            return existing.get();
        }

        Map<String, Object> variables = workflowEngine.getProcessInstanceVariables(processInstanceKey);
        String businessKey = extractBusinessKey(variables);

        List<com.ethiopiaone.integration.domain.model.EngineUserTask> engineTasks =
                workflowEngine.findAllUserTasks(processInstanceKey);
        String bpmnProcessId = engineTasks.isEmpty()
                ? "process-passport-application"
                : engineTasks.get(0).bpmnProcessId();

        WorkflowInstance instance = instanceRepository.save(
                WorkflowInstance.builder()
                        .processInstanceKey(processInstanceKey)
                        .bpmnProcessId(bpmnProcessId)
                        .processDefinitionKey(0L)
                        .businessKey(businessKey)
                        .correlationId(UUID.randomUUID())
                        .status(WorkflowInstanceStatus.ACTIVE)
                        .variables(variables)
                        .build()
        );

        log.info("Adopted instance {}: businessKey={}", processInstanceKey, businessKey);
        orchestrationService.reconcileInstance(instance);
        return instance;
    }

    private String extractBusinessKey(Map<String, Object> variables) {
        Object bk = variables.get("applicationNumber");
        if (bk != null) return bk.toString();
        bk = variables.get("businessKey");
        if (bk != null) return bk.toString();
        return "UNKNOWN-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /**
     * Sets variables on a process instance and resolves all active incidents.
     * Used to unstick a process that failed at a gateway due to missing variables.
     */
    @Transactional
    public void resolveIncident(long processInstanceKey, Map<String, Object> variables) {
        workflowEngine.setVariables(processInstanceKey, variables);
        log.info("Set variables on process instance {}: {}", processInstanceKey, variables.keySet());

        List<EngineIncident> incidents = workflowEngine.getIncidents(processInstanceKey);
        for (EngineIncident incident : incidents) {
            workflowEngine.resolveIncident(incident.incidentKey());
            log.info("Resolved incident {} on process instance {}", incident.incidentKey(), processInstanceKey);
        }

        WorkflowInstance instance = instanceRepository.findByProcessInstanceKey(processInstanceKey)
                .orElseThrow(() -> new WorkflowInstanceNotFoundException(processInstanceKey));

        List<WorkflowTask> openTasks = orchestrationService.reconcileInstance(instance);
        refreshApplicationCurrentTask(instance, openTasks);
    }

    // --- shared internals: single place each side effect happens ---

    private WorkflowTask claimTaskInternal(WorkflowTask task, String assignee) {
        workflowEngine.assignUserTask(task.getUserTaskKey(), assignee);

        return taskRepository.save(copyWith(task)
                .state(WorkflowTaskState.ASSIGNED)
                .assignee(assignee)
                .claimedAt(LocalDateTime.now())
                .build());
    }

    private WorkflowTask completeTaskInternal(WorkflowTask task, Map<String, Object> variables) {
        workflowEngine.completeUserTask(task.getUserTaskKey(), variables);

        WorkflowTask completed = taskRepository.save(copyWith(task)
                .state(WorkflowTaskState.COMPLETED)
                .completedAt(LocalDateTime.now())
                .build());

        finishUpAfterCompletion(task.getProcessInstanceKey());
        return completed;
    }

    /**
     * After completing an engine task, mirrors any newly opened tasks, marks
     * the instance completed when the process has no open tasks left, and
     * refreshes the application's current task pointer.
     */
    private void finishUpAfterCompletion(Long processInstanceKey) {
        WorkflowInstance instance = instanceRepository.findByProcessInstanceKey(processInstanceKey)
                .orElseThrow(() -> new WorkflowInstanceNotFoundException(processInstanceKey));

        List<WorkflowTask> openTasks = orchestrationService.syncOpenTasks(instance);
        orchestrationService.completeInstanceIfFinished(instance);
        refreshApplicationCurrentTask(instance, openTasks);
    }

    private void refreshApplicationCurrentTask(
            WorkflowInstance instance,
            List<WorkflowTask> openTasks
    ) {
        if (instance.getCitizenApplicationId() == null) {
            return;
        }

        citizenApplicationRepository.findById(instance.getCitizenApplicationId())
                .ifPresent(application -> {
                    WorkflowTask current = openTasks.isEmpty() ? null : openTasks.get(0);
                    application.updateCurrentTask(
                            current != null ? current.getId() : null,
                            current != null ? current.getUserTaskKey() : null
                    );
                    citizenApplicationRepository.save(application);
                });
    }

    /**
     * Applies the internal WorkflowStep transition mapped to the completed
     * user task element, when the application is in a state where the
     * transition is allowed. Task completion itself is never rolled back.
     */
    private void advanceDomainIfAllowed(
            String applicationNumber,
            String elementId,
            List<String> candidateGroups,
            String changedBy,
            String comment,
            Map<String, Object> variables
    ) {
        Optional<WorkflowAction> action = workflowProperties.resolveAction(elementId, variables);
        if (action.isEmpty()) {
            // Processes authored in the Atlas Workflow Modeler generate their
            // own element ids (e.g. UserTask_1) that are not in the
            // task-element-ids config, so fall back to inferring the action
            // from the task's candidate groups before giving up.
            String csv = candidateGroups != null && !candidateGroups.isEmpty()
                    ? String.join(",", candidateGroups)
                    : null;
            action = workflowProperties.resolveActionByRole(csv, variables);
            if (action.isPresent()) {
                log.info("Element '{}' is not in task-element-ids; inferred action {} "
                                + "from candidate groups '{}'",
                        elementId, action.get(), csv);
            }
        }
        if (action.isEmpty()) {
            log.debug("No WorkflowAction mapped for element '{}' (candidate groups {}); "
                            + "application status unchanged",
                    elementId, candidateGroups);
            return;
        }

        CitizenApplication application = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));

        try {
            AllowedTransition transition = transitionService.getTransition(
                    application.getApplicationStatus(),
                    application.getCurrentWorkflowStep(),
                    action.get()
            );

            citizenApplicationService.changeStatus(
                    application.getId(),
                    transition.nextStatus(),
                    transition.nextStep(),
                    transition.outcome(),
                    changedBy != null ? changedBy : "system",
                    application.getAssignedAgency(),
                    application.getAssignedRole(),
                    application.getAssignedOfficer(),
                    comment
            );

            log.info("Advanced application {}: {} -> {} at step {}",
                    applicationNumber,
                    action.get(),
                    transition.nextStatus(),
                    transition.nextStep());
        } catch (IllegalArgumentException | DuplicateWorkflowStateException ex) {
            log.warn("Task '{}' completed but application {} stays at {}/{}: {}",
                    elementId,
                    applicationNumber,
                    application.getApplicationStatus(),
                    application.getCurrentWorkflowStep(),
                    ex.getMessage());
        }
    }

    /**
     * Resolves an open legacy (Camunda-mirror) task for the application's
     * process instance and element, if any. Returns empty when the application
     * has no tracked legacy instance or no matching open task.
     */
    private Optional<WorkflowTask> findOpenLegacyTask(String applicationNumber, String elementId) {
        return instanceRepository.findByBusinessKey(applicationNumber)
                .flatMap(instance -> taskRepository.findOpenByProcessInstanceAndElement(
                        instance.getProcessInstanceKey(), elementId));
    }

    /**
     * Resolves an open custom-engine task by the business key of its instance
     * and its element id.
     */
    private Optional<com.ethiopiaone.integration.customwf.domain.model.CustomWfTask> findOpenCustomTask(
            String applicationNumber,
            String elementId
    ) {
        return customTaskRepository.findOpen().stream()
                .filter(t -> elementId.equals(t.elementId()))
                .filter(t -> applicationNumber.equals(businessKeyForTask(t)))
                .findFirst();
    }

    private String businessKeyForTask(
            com.ethiopiaone.integration.customwf.domain.model.CustomWfTask task) {
        return customInstanceRepository.findById(task.instanceId())
                .map(CustomWfInstance::businessKey)
                .orElse(null);
    }

    /**
     * Engine-agnostic domain bridge for custom-engine completions, mirroring
     * {@link #advanceDomainIfAllowed}. The custom engine owns its own token
     * movement, so without this call a task completed through the façade would
     * leave the citizen application status and correction/rejection notes stale
     * (the bug fixed here). Runs in the caller's transaction so the engine
     * completion and the domain transition stay atomic, consistent with
     * {@code citizenResubmit}. No-ops when the application number is unknown or
     * the element maps to no known workflow action.
     */
    private void advanceCustomDomain(
            String applicationNumber,
            String elementId,
            String candidateGroups,
            String actor,
            Map<String, Object> variables
    ) {
        if (applicationNumber == null || applicationNumber.isBlank() || elementId == null) {
            return;
        }
        customWorkflowDomainAdvancementService.advanceAfterCompletion(
                applicationNumber, elementId, candidateGroups, actor, variables);
    }

    /**
     * Copies the completion variables and folds the façade's standalone
     * {@code comment} / {@code correctionReason} arguments in as bridge
     * variables, so {@link CustomWorkflowDomainAdvancementService} records the
     * same note text the legacy path would. Existing keys are preserved.
     */
    private Map<String, Object> mergeNotesIntoVariables(
            Map<String, Object> variables,
            String comment,
            String correctionReason
    ) {
        Map<String, Object> merged = new java.util.LinkedHashMap<>();
        if (variables != null) {
            merged.putAll(variables);
        }
        if (comment != null && !comment.isBlank()) {
            merged.putIfAbsent("comment", comment);
        }
        if (correctionReason != null && !correctionReason.isBlank()) {
            merged.putIfAbsent("correctionReason", correctionReason);
        }
        return merged;
    }

    /**
     * Maps a custom-engine task to an ephemeral (unsaved) domain task so the
     * legacy task façade can present both engines uniformly. The custom id is
     * surfaced as the {@code userTaskKey} to match the worklist response, and
     * nothing is written to the legacy mirror.
     */
    private WorkflowTask toEphemeralTask(
            com.ethiopiaone.integration.customwf.domain.model.CustomWfTask task) {
        return WorkflowTask.builder()
                .id(UUID.randomUUID())
                .userTaskKey(task.id())
                .processInstanceKey(task.instanceId())
                .elementId(task.elementId())
                .taskName(task.taskName())
                .businessKey(businessKeyForTask(task))
                .assignee(task.assignee())
                .requiredRole(splitFirst(task.candidateGroups()))
                .candidateGroups(parseCandidateGroups(task.candidateGroups()))
                .state(mapCustomTaskState(task.state()))
                .createdAt(task.createdAt())
                .claimedAt(task.claimedAt())
                .completedAt(task.completedAt())
                .build();
    }

    private java.util.List<String> parseCandidateGroups(String csv) {
        if (csv == null || csv.isBlank()) {
            return java.util.List.of();
        }
        return java.util.Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private WorkflowTaskState mapCustomTaskState(
            com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState state) {
        return switch (state) {
            case ASSIGNED -> WorkflowTaskState.ASSIGNED;
            case COMPLETED -> WorkflowTaskState.COMPLETED;
            case CANCELED -> WorkflowTaskState.CANCELED;
            case CREATED -> WorkflowTaskState.CREATED;
        };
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
                .candidateGroups(task.getCandidateGroups())
                .state(task.getState())
                .createdAt(task.getCreatedAt())
                .claimedAt(task.getClaimedAt())
                .completedAt(task.getCompletedAt());
    }

    /**
     * Enforces that the caller holds a role allowed to act on the task.
     * Considers the full candidate group set when present, otherwise the
     * single required role. Throws {@link InsufficientWorkflowRoleException}
     * if the check fails.
     */
    private void enforceRole(WorkflowTask task, String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        java.util.Collection<String> candidates = task.getCandidateGroups() != null
                ? task.getCandidateGroups()
                : (task.getRequiredRole() != null
                        ? java.util.List.of(task.getRequiredRole())
                        : java.util.List.of());
        if (!workflowProperties.canUserActOnTask(username, candidates)) {
            String label = candidates.isEmpty() ? "none" : String.join(",", candidates);
            throw new InsufficientWorkflowRoleException(username, label);
        }
    }

    /**
     * Ensures the variables required by BPMN exclusive gateways are present
     * before completing a user task. Without these, the engine gateway will
     * throw an incident because the condition expression cannot be evaluated.
     *
     * <ul>
     *   <li>{@code Activity_1272mt7} (Review Documents) → {@code docValid}</li>
     *   <li>{@code Activity_0pay001} (Verify Payment)   → {@code paymentValid}</li>
     *   <li>{@code Activity_0l9am06} (Approve)           → {@code approved}</li>
     * </ul>
     */
    private Map<String, Object> ensureGatewayVariables(
            String elementId,
            Map<String, Object> variables
    ) {
        Map<String, Object> enriched = new java.util.LinkedHashMap<>(
                variables != null ? variables : java.util.Map.of()
        );

        switch (elementId) {
            case "Activity_1272mt7" ->
                    enriched.putIfAbsent("docValid", true);
            case "Activity_0pay001" ->
                    enriched.putIfAbsent("paymentValid", true);
            case "Activity_0l9am06" ->
                    enriched.putIfAbsent("approved", true);
            default -> { }
        }

        return enriched;
    }
}
