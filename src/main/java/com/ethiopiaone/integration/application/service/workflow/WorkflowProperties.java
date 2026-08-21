package com.ethiopiaone.integration.application.service.workflow;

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

    private String autoDeployResource = "classpath:passport-process-new.bpmn";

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
     * maps to {@link WorkflowAction#REJECT} instead of the default
     * {@link WorkflowAction#VERIFY_DOCUMENTS}.
     */
    public Optional<WorkflowAction> resolveAction(String elementId, Map<String, Object> variables) {
        if (variables == null || variables.isEmpty()) {
            return resolveAction(elementId);
        }
        String baseAction = taskElementIds.get(elementId);
        if (baseAction == null) {
            return Optional.empty();
        }

        return switch (baseAction) {
            case "VERIFY_DOCUMENTS" -> {
                Boolean docValid = resolveBooleanVar(variables, "docValid").orElse(true);
                yield docValid ? Optional.of(WorkflowAction.SEND_TO_PAYMENT)
                        : Optional.of(WorkflowAction.REJECT);
            }
            case "PAYMENT_CONFIRMED" -> {
                Boolean paymentValid = resolveBooleanVar(variables, "paymentValid").orElse(true);
                yield paymentValid ? Optional.of(WorkflowAction.PAYMENT_CONFIRMED)
                        : Optional.of(WorkflowAction.PAYMENT_FAILED);
            }
            case "APPROVE" -> {
                Boolean approved = resolveBooleanVar(variables, "approved").orElse(true);
                yield approved ? Optional.of(WorkflowAction.APPROVE)
                        : Optional.of(WorkflowAction.REJECT);
            }
            default -> resolveAction(elementId);
        };
    }

    private Optional<Boolean> resolveBooleanVar(Map<String, Object> variables, String key) {
        Object val = variables.get(key);
        if (val instanceof Boolean b) return Optional.of(b);
        if (val instanceof String s) return Optional.of(Boolean.parseBoolean(s));
        return Optional.empty();
    }

    public String resolveTaskName(String elementId) {
        return taskNames.getOrDefault(elementId, elementId);
    }

    /**
     * Resolves the required role for a BPMN user task element. Falls back
     * to the engine-provided candidate group when no config mapping exists.
     */
    public String resolveTaskRole(String elementId, List<String> engineCandidateGroups) {
        String fromConfig = taskRoles.get(elementId);
        if (fromConfig != null && !fromConfig.isBlank()) {
            return fromConfig;
        }
        if (engineCandidateGroups != null && !engineCandidateGroups.isEmpty()) {
            return engineCandidateGroups.get(0);
        }
        return null;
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

    @Getter
    @Setter
    public static class ProcessDefinition {

        private UUID serviceId;
        private String serviceCategory;
        private String bpmnProcessId;
        private String resource;
    }

    @Getter
    @Setter
    public static class JobWorkerBinding {

        private String jobType;
        private String serviceAction;
        private Integer maxJobsActive;
    }
}
