package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowTaskRepository;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.exception.FormValidationException;
import com.ethiopiaone.integration.domain.exception.InsufficientWorkflowRoleException;
import com.ethiopiaone.integration.domain.exception.LegacyEngineRetiredException;
import com.ethiopiaone.integration.domain.exception.WorkflowTaskNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskWorklistResponse;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import com.ethiopiaone.integration.customwf.application.service.CustomWfTaskHistoryService;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowTaskService {

    private final WorkflowTaskRepository taskRepository;
    private final WorkflowInstanceRepository instanceRepository;
    private final CitizenApplicationRepository citizenApplicationRepository;
    private final WorkflowProperties workflowProperties;
    private final WorkflowWebMapper webMapper;
    private final com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository customTaskRepository;
    private final com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository customInstanceRepository;
    private final com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService customEngine;
    private final CustomWorkflowDomainAdvancementService customWorkflowDomainAdvancementService;
    private final CustomWfTaskHistoryService customWfTaskHistoryService;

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
            throw new LegacyEngineRetiredException(task.getUserTaskKey(), task.getBusinessKey());
        }

        com.ethiopiaone.integration.customwf.domain.model.CustomWfTask customTask =
                customTaskRepository.findById(userTaskKey)
                        .orElseThrow(() -> new WorkflowTaskNotFoundException(userTaskKey));
        enforceRole(toEphemeralTask(customTask), changedBy != null ? changedBy : assignee);
        return toEphemeralTask(customEngine.claimTask(userTaskKey, assignee));
    }

    @Transactional
    public WorkflowTask completeTask(
            long userTaskKey,
            Map<String, Object> variables,
            String changedBy,
            String callerUsername
    ) {
        Optional<WorkflowTask> legacy = taskRepository.findByUserTaskKey(userTaskKey);
        if (legacy.isPresent()) {
            WorkflowTask task = legacy.get();
            throw new LegacyEngineRetiredException(task.getUserTaskKey(), task.getBusinessKey());
        }

        com.ethiopiaone.integration.customwf.domain.model.CustomWfTask customTask =
                customTaskRepository.findById(userTaskKey)
                        .orElseThrow(() -> new WorkflowTaskNotFoundException(userTaskKey));

        // 409: already completed.
        if (customTask.state() == com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState.COMPLETED) {
            throw new IllegalStateException("Task " + userTaskKey + " is already completed");
        }

        // 403: the authenticated caller must be able to act on the task.
        enforceRole(toEphemeralTask(customTask), callerUsername);

        String actor = changedBy != null && !changedBy.isBlank()
                ? changedBy
                : (callerUsername != null && !callerUsername.isBlank() ? callerUsername : customTask.assignee());

        Map<String, Object> toStore = variables == null ? Map.of() : variables;

        // Form-driven path (default for tasks carrying a published form) or the
        // legacy raw-JSON path, which is restricted to the ADMIN/debug role.
        String formKey = customTask.formKey();
        if (formKey != null && !formKey.isBlank()) {
            Optional<FormSchema> schema = formSchemaService.schemaForFormKey(formKey);
            if (schema.isPresent()) {
                toStore = formSchemaService.validateTaskVariables(schema.get(), variables);
            } else {
                // formKey referenced but no published form: raw path, admin only.
                requireAdmin(callerUsername);
            }
        } else {
            requireAdmin(callerUsername);
        }

        customEngine.completeTask(userTaskKey, toStore);

        // Record completion history (completedBy, completedAt, submitted values).
        String businessKey = customInstanceRepository.findById(customTask.instanceId())
                .map(CustomWfInstance::businessKey).orElse(null);
        customWfTaskHistoryService.recordCompletion(customTask, businessKey, actor, toStore);

        // Domain bridge into citizen application status / task notes.
        advanceCustomDomain(
                businessKeyForTask(customTask),
                customTask.elementId(),
                customTask.candidateGroups(),
                actor,
                toStore);

        return toEphemeralTask(customTaskRepository.findById(userTaskKey).orElse(customTask));
    }

    private void requireAdmin(String username) {
        if (username == null || !workflowProperties.isSuperAdmin(username)) {
            throw new InsufficientWorkflowRoleException(username == null ? "anonymous" : username, "SUPER_ADMIN");
        }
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
            throw new LegacyEngineRetiredException(legacyTask.getUserTaskKey(), legacyTask.getBusinessKey());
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
            throw new LegacyEngineRetiredException(legacyTask.getUserTaskKey(), legacyTask.getBusinessKey());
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
            throw new LegacyEngineRetiredException(legacyTask.getUserTaskKey(), legacyTask.getBusinessKey());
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
     * Engine-agnostic domain bridge for custom-engine completions. The custom
     * engine owns its own token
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
     * officer's wording as the note text. Existing keys are preserved.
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
                .formKey(task.formKey())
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

}
