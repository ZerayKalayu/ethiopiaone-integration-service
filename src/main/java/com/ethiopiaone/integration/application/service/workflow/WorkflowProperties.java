package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.domain.model.form.FormSchema;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowAction;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Workflow orchestration settings:
 * <ul>
 *   <li>processDefinitions: maps a citizen service category to a BPMN process id.</li>
 *   <li>taskElementIds: maps a BPMN user task element id to the internal
 *       {@link WorkflowAction} it drives.</li>
 *   <li>taskNames: human readable labels for BPMN user task element ids.</li>
 * </ul>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "ethiopiaone.workflow")
public class WorkflowProperties {

    private boolean autoDeployEnabled = false;

    /**
     * When {@code true} (default, current behaviour) an application with no
     * matching active custom-engine definition falls back to the legacy
     * Camunda/Zeebe path. Set to {@code false} to make the Malam engine the only
     * orchestrator (no Camunda fallback). Default keeps existing behaviour.
     */
    private boolean legacyCamundaEnabled = true;

    private String autoDeployResource = "classpath:passport-process-new.bpmn";

    private List<String> autoDeployResources = new ArrayList<>();

    private boolean taskSyncEnabled = true;

    private long taskSyncIntervalMs = 15_000;

    private List<ProcessDefinition> processDefinitions = new ArrayList<>();

    private List<JobWorkerBinding> jobWorkers = new ArrayList<>();

    private Map<String, String> taskElementIds = new LinkedHashMap<>();

    private Map<String, String> taskNames = new LinkedHashMap<>();

    private Map<String, String> taskRoles = new LinkedHashMap<>();

    private Map<String, String> userWorkflowRoles = new LinkedHashMap<>();

    /**
     * DB-backed role service. Lazily injected via ObjectProvider to avoid
     * circular dependency (WorkflowProperties is created before the full
     * application context).
     */
    @Setter
    private ObjectProvider<UserWorkflowRoleService> userWorkflowRoleServiceProvider;

    /**
     * Process-model metadata (task names / candidate roles parsed at deploy
     * time). Lazily injected via ObjectProvider for the same reason as
     * {@link #userWorkflowRoleServiceProvider}.
     */
    @Setter
    private ObjectProvider<ProcessDefinitionMetadataService> processDefinitionMetadataProvider;

    public Optional<String> resolveBpmnProcessId(String serviceCategory) {
        if (serviceCategory == null) {
            return Optional.empty();
        }
        return processDefinitions.stream()
                .filter(p -> serviceCategory.equalsIgnoreCase(p.getServiceCategory()))
                .map(ProcessDefinition::getBpmnProcessId)
                .findFirst();
    }

    public Optional<WorkflowAction> resolveAction(String elementId) {
        String name = taskElementIds.get(elementId);
        if (name == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(WorkflowAction.valueOf(name));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /**
     * Resolves the workflow action for a completed user task, optionally
     * considering completion variables to pick a variable-aware action.
     * For example, completing "Review Documents" with {@code docValid=false}
     * routes the engine through the BPMN correction loop, so it maps to
     * {@link WorkflowAction#RETURN_FOR_CORRECTION} (not a terminal reject)
     * unless {@code rejectPermanently=true} was set for a terminal rejection.
     */
    public Optional<WorkflowAction> resolveAction(String elementId, Map<String, Object> variables) {
        String baseAction = taskElementIds.get(elementId);
        if (baseAction == null) {
            return Optional.empty();
        }
        return applyVariableLogic(baseAction, variables);
    }

    /**
     * Role-based fallback for processes whose user tasks are not listed in the
     * {@code task-element-ids} map (for example BPMN authored in the Atlas
     * Workflow Modeler, which generates its own element ids such as
     * {@code UserTask_1}). Infers the base action from the task's candidate
     * groups and then applies the same variable-aware refinement used for
     * config-mapped element ids, so completion variables ({@code docValid},
     * {@code paymentValid}, {@code approved}, {@code rejectPermanently}) still
     * drive corrections and rejections.
     *
     * <p>Candidate groups are matched in priority order (most specific first)
     * and may be a comma-separated list. Returns empty when no group maps to a
     * known action, leaving the domain unchanged.</p>
     *
     * @param candidateGroupsCsv comma-separated candidate groups of the completed task
     * @param variables          completion variables (may be null/empty)
     */
    public Optional<WorkflowAction> resolveActionByRole(String candidateGroupsCsv,
                                                        Map<String, Object> variables) {
        if (candidateGroupsCsv == null || candidateGroupsCsv.isBlank()) {
            return Optional.empty();
        }
        for (String raw : candidateGroupsCsv.split(",")) {
            String group = raw.trim().toUpperCase(java.util.Locale.ROOT);
            if (group.isEmpty()) {
                continue;
            }
            String baseAction = switch (group) {
                case "SUPERVISOR", "APPROVER" -> "APPROVE";
                case "PAYMENT_OFFICER", "PAYMENT", "CASHIER" -> "PAYMENT_CONFIRMED";
                case "REVIEWER" -> "VERIFY_DOCUMENTS";
                case "RECEPTIONIST" -> "MARK_RECEIVED";
                default -> null;
            };
            if (baseAction != null) {
                return applyVariableLogic(baseAction, variables);
            }
        }
        return Optional.empty();
    }

    /**
     * Refines a base action (from either the element-id config or the role
     * fallback) using the completion variables. Extracted so both paths share
     * identical semantics.
     */
    private Optional<WorkflowAction> applyVariableLogic(String baseAction,
                                                        Map<String, Object> variables) {
        if (variables == null || variables.isEmpty()) {
            try {
                return Optional.of(WorkflowAction.valueOf(baseAction));
            } catch (IllegalArgumentException ex) {
                return Optional.empty();
            }
        }

        boolean terminalReject = resolveBooleanVar(variables, "rejectPermanently").orElse(false);

        return switch (baseAction) {
            case "VERIFY_DOCUMENTS" -> {
                Boolean docValid = resolveBooleanVar(variables, "docValid").orElse(true);
                if (docValid) {
                    yield Optional.of(WorkflowAction.SEND_TO_PAYMENT);
                }
                yield terminalReject
                        ? Optional.of(WorkflowAction.REJECT)
                        : Optional.of(WorkflowAction.RETURN_FOR_CORRECTION);
            }
            case "PAYMENT_CONFIRMED" -> {
                Boolean paymentValid = resolveBooleanVar(variables, "paymentValid").orElse(true);
                if (paymentValid) {
                    yield Optional.of(WorkflowAction.PAYMENT_CONFIRMED);
                }
                yield terminalReject
                        ? Optional.of(WorkflowAction.PAYMENT_FAILED)
                        : Optional.of(WorkflowAction.RETURN_FOR_CORRECTION);
            }
            case "APPROVE" -> {
                Boolean approved = resolveBooleanVar(variables, "approved").orElse(true);
                if (approved) {
                    yield Optional.of(WorkflowAction.APPROVE);
                }
                yield terminalReject
                        ? Optional.of(WorkflowAction.REJECT)
                        : Optional.of(WorkflowAction.RETURN_FOR_CORRECTION);
            }
            default -> {
                try {
                    yield Optional.of(WorkflowAction.valueOf(baseAction));
                } catch (IllegalArgumentException ex) {
                    yield Optional.empty();
                }
            }
        };
    }

    private Optional<Boolean> resolveBooleanVar(Map<String, Object> variables, String key) {
        Object val = variables.get(key);
        if (val instanceof Boolean b) return Optional.of(b);
        if (val instanceof String s) return Optional.of(Boolean.parseBoolean(s));
        return Optional.empty();
    }

    public String resolveTaskName(String elementId) {
        // DB-backed process-model metadata first; YAML fallback for processes
        // deployed without discoverable metadata (e.g. passport).
        ProcessDefinitionMetadataService metadata = metadataServiceOrNull();
        if (metadata != null) {
            Optional<String> fromDb = metadata.findTaskName(elementId);
            if (fromDb.isPresent()) {
                return fromDb.get();
            }
        }
        return taskNames.getOrDefault(elementId, elementId);
    }

    /**
     * Resolves the roles allowed to act on a BPMN user task. Prefers an
     * explicit config mapping (taskRoles) when present; otherwise uses the
     * candidate groups discovered from the process model at deploy time;
     * finally falls back to the engine-provided candidate groups. Super admin
     * and empty sets are handled by the callers via {@link #canUserActOnTask}.
     */
    public List<String> resolveTaskRoles(String elementId, List<String> engineCandidateGroups) {
        String fromConfig = taskRoles.get(elementId);
        if (fromConfig != null && !fromConfig.isBlank()) {
            return splitRoles(fromConfig);
        }
        ProcessDefinitionMetadataService metadata = metadataServiceOrNull();
        if (metadata != null) {
            Optional<List<String>> fromDb = metadata.findCandidateGroups(elementId);
            if (fromDb.isPresent()) {
                return fromDb.get();
            }
        }
        if (engineCandidateGroups != null && !engineCandidateGroups.isEmpty()) {
            return engineCandidateGroups.stream().distinct().toList();
        }
        return List.of();
    }

    /**
     * Like {@link #resolveTaskRoles} but returns the first/primary role, used
     * as the task's representative required role for backward compatibility.
     */
    public String resolveTaskRole(String elementId, List<String> engineCandidateGroups) {
        List<String> roles = resolveTaskRoles(elementId, engineCandidateGroups);
        return roles.isEmpty() ? null : roles.get(0);
    }

    private ProcessDefinitionMetadataService metadataServiceOrNull() {
        if (processDefinitionMetadataProvider == null) {
            return null;
        }
        return processDefinitionMetadataProvider.getIfAvailable();
    }

    private List<String> splitRoles(String raw) {
        return java.util.Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    public java.util.Set<String> getUserWorkflowRoles(String username) {
        if (username == null) return java.util.Set.of();

        // DB-backed lookup (primary)
        if (userWorkflowRoleServiceProvider != null) {
            UserWorkflowRoleService dbService = userWorkflowRoleServiceProvider.getIfAvailable();
            if (dbService != null) {
                Set<String> fromDb = dbService.getRolesForUsername(username);
                if (!fromDb.isEmpty()) {
                    return fromDb;
                }
            }
        }

        // YAML fallback (pre-DB or DB has no rows for this user)
        String roles = userWorkflowRoles.get(username);
        if (roles == null || roles.isBlank()) return java.util.Set.of();
        return java.util.Arrays.stream(roles.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(java.util.stream.Collectors.toSet());
    }

    public boolean isSuperAdmin(String username) {
        return getUserWorkflowRoles(username).contains("SUPER_ADMIN");
    }

    /**
     * Returns true when the user holds the given role (or is a super-admin
     * who may act on any task). When the task has no required role, access
     * is always granted.
     */
    public boolean canUserActOnTask(String username, String requiredRole) {
        if (requiredRole == null || requiredRole.isBlank()) {
            return true;
        }
        if (isSuperAdmin(username)) {
            return true;
        }
        return getUserWorkflowRoles(username).contains(requiredRole);
    }

    /**
     * Returns true when the user may act on a task that is open to any of the
     * given candidate roles/group. An empty candidate set grants access to
     * any user (no role restriction). A super-admin may act on any task.
     */
    public boolean canUserActOnTask(String username, java.util.Collection<String> candidateRoles) {
        if (candidateRoles == null || candidateRoles.isEmpty()) {
            return true;
        }
        if (isSuperAdmin(username)) {
            return true;
        }
        java.util.Set<String> userRoles = getUserWorkflowRoles(username);
        return candidateRoles.stream().anyMatch(userRoles::contains);
    }

    @Getter
    @Setter
    public static class ProcessDefinition {

        private UUID serviceId;
        private String serviceCategory;
        private String bpmnProcessId;
        private String resource;

        /** Dynamic form schema (JSON-Schema-like) for this service, if any. */
        private FormSchema formSchema;

        /**
         * Per-service-type form schemas keyed by canonical type code
         * (e.g. {@code NEW}, {@code RENEWAL}, {@code LOST}). A type-specific
         * schema takes precedence over {@link #formSchema} for submissions that
         * carry a matching {@code serviceType}.
         */
        private Map<String, FormSchema> typeFormSchemas = new LinkedHashMap<>();
    }

    @Getter
    @Setter
    public static class JobWorkerBinding {

        private String jobType;
        private String serviceAction;
        private Integer maxJobsActive;
    }
}
