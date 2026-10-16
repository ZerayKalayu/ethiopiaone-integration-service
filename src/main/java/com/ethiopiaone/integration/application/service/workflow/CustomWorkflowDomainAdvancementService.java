package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.exception.DuplicateWorkflowStateException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.infrastructure.email.TaskNotificationService;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.AllowedTransition;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Bridges the Camunda-free custom engine back to the citizen application domain.
 * <p>
 * When a user task completes on the custom engine the application's
 * {@code applicationStatus} is NOT automatically advanced — the custom engine
 * only manages its own {@code CustomWfInstanceStatus}. This service mirrors the
 * domain-advancement logic from {@link WorkflowTaskService} (which handles the
 * Camunda path) so that custom-engine completions produce the same status
 * transitions on the citizen application.
 * <p>
 * Called from {@link com.ethiopiaone.integration.customwf.infrastructure.web.controller.CustomWorkflowController}
 * <strong>after</strong> the engine-level task completion succeeds, ensuring
 * that a domain-side failure does not roll back the engine advancement.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomWorkflowDomainAdvancementService {

    private final WorkflowProperties workflowProperties;
    private final WorkflowTransitionService transitionService;
    private final CitizenApplicationService citizenApplicationService;
    private final CitizenApplicationRepository citizenApplicationRepository;
    private final CustomWfInstanceRepository customWfInstanceRepository;
    private final TaskNoteService taskNoteService;
    private final TaskNotificationService taskNotificationService;

    /**
     * Called after a custom-engine user task completes. Determines the
     * corresponding workflow action from the element ID and completion variables,
     * then advances (or corrects / rejects) the citizen application domain.
     */
    @Transactional
    public void advanceAfterCompletion(
            String applicationNumber,
            String elementId,
            String candidateGroupsCsv,
            String actor,
            Map<String, Object> variables
    ) {
        if (applicationNumber == null || applicationNumber.isBlank()) {
            return;
        }
        if (actor == null || actor.isBlank()) {
            actor = "system";
        }

        String comment = extractComment(variables);

        // Citizen resubmission is a special case handled differently
        if ("Citizen_Resubmit".equals(elementId)) {
            handleResubmission(applicationNumber, actor, comment, variables);
            return;
        }

        // Terminal-outcome bridge. The custom engine only records that an
        // instance reached COMPLETED, not *which* end event fired, so the
        // approved/rejected outcome is read from the instance's final variables
        // (the DMN result variable `decision`, or the gateway variables
        // `approved`/`docValid`). This must run before the element/role
        // inference below, which cannot see the DMN output and would otherwise
        // leave the application stuck at UNDER_REVIEW while the engine is done.
        CitizenApplication currentApp = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElse(null);
        if (currentApp != null) {
            Optional<WorkflowAction> terminalAction = resolveTerminalAction(currentApp);
            if (terminalAction.isPresent()) {
                handleTerminalOutcome(applicationNumber, terminalAction.get(), actor, comment);
                return;
            }
        }

        Optional<WorkflowAction> actionOpt = workflowProperties.resolveAction(elementId, variables);
        if (actionOpt.isEmpty()) {
            // Processes authored in the Atlas Workflow Modeler generate their own
            // element ids (e.g. UserTask_1) that are not in the task-element-ids
            // config, so fall back to inferring the action from the task's
            // candidate groups before giving up on advancing the domain.
            actionOpt = workflowProperties.resolveActionByRole(candidateGroupsCsv, variables);
            if (actionOpt.isPresent()) {
                log.info("Custom domain bridge: element '{}' is not in task-element-ids; " +
                                "inferred action {} from candidate groups '{}'",
                        elementId, actionOpt.get(), candidateGroupsCsv);
            }
        }
        if (actionOpt.isEmpty()) {
            log.debug("Custom domain bridge: no WorkflowAction for element '{}' (candidate groups '{}'); " +
                            "application {} unchanged",
                    elementId, candidateGroupsCsv, applicationNumber);
            return;
        }

        WorkflowAction action = actionOpt.get();

        switch (action) {
            case RETURN_FOR_CORRECTION -> handleCorrection(
                    applicationNumber, elementId, candidateGroupsCsv, actor, comment);
            case REJECT, PAYMENT_FAILED -> handleRejection(applicationNumber, actor, comment);
            default -> handleAdvance(applicationNumber, action, actor, comment);
        }
    }

    // ---------- Normal forward advance (same as WorkflowTaskService.advanceDomainIfAllowed) ----------

    private void handleAdvance(
            String applicationNumber,
            WorkflowAction action,
            String actor,
            String comment
    ) {
        CitizenApplication app = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElse(null);
        if (app == null) {
            log.warn("Custom domain bridge: application {} not found; cannot advance", applicationNumber);
            return;
        }

        try {
            AllowedTransition transition = transitionService.getTransition(
                    app.getApplicationStatus(),
                    app.getCurrentWorkflowStep(),
                    action
            );

            citizenApplicationService.changeStatus(
                    app.getId(),
                    transition.nextStatus(),
                    transition.nextStep(),
                    transition.outcome(),
                    actor,
                    app.getAssignedAgency(),
                    app.getAssignedRole(),
                    app.getAssignedOfficer(),
                    comment
            );

            log.info("Custom engine advanced application {}: {} -> {} at step {}",
                    applicationNumber, action, transition.nextStatus(), transition.nextStep());
        } catch (IllegalArgumentException | DuplicateWorkflowStateException ex) {
            log.warn("Custom engine task on '{}' completed but application {} stays at {}/{}: {}",
                    applicationNumber, app.getApplicationStatus(), app.getCurrentWorkflowStep(), ex.getMessage());
        }
    }

    // ---------- Correction (return for citizen correction) ----------

    private void handleCorrection(
            String applicationNumber,
            String elementId,
            String candidateGroupsCsv,
            String actor,
            String reason
    ) {
        CitizenApplication app = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElse(null);
        if (app == null) {
            log.warn("Custom domain bridge: application {} not found; cannot record correction", applicationNumber);
            return;
        }

        // Graceful terminal fallback: once the correction cap is reached
        if (app.currentCorrectionCount() >= TaskNoteService.MAX_CORRECTION_RETURNS) {
            log.warn("Application {} reached the max of {} correction returns; forcing terminal rejection",
                    applicationNumber, TaskNoteService.MAX_CORRECTION_RETURNS);
            handleRejection(applicationNumber, actor,
                    "Maximum correction returns reached (" + TaskNoteService.MAX_CORRECTION_RETURNS
                            + "); application rejected.");
            return;
        }

        java.util.List<String> groups = candidateGroupsCsv != null
                ? Arrays.stream(candidateGroupsCsv.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList()
                : java.util.List.of();
        String authorRole = workflowProperties.resolveTaskRole(elementId, groups);
        WorkflowStep returnStep = WorkflowStep.valueOf(returnStepForElement(elementId));
        String gatewayTarget = returnGatewayTargetForElement(elementId);

        taskNoteService.recordCorrectionRequest(
                applicationNumber,
                null,
                actor,
                authorRole,
                reason != null && !reason.isBlank()
                        ? reason : "Information or document correction required",
                returnStep
        );

        // Re-read to get the updated correction count for the notification
        CitizenApplication updated = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElse(null);
        int currentCount = updated != null ? updated.currentCorrectionCount() : 0;

        taskNotificationService.notifyCorrectionRequested(
                applicationNumber,
                reason,
                gatewayTarget,
                currentCount,
                TaskNoteService.MAX_CORRECTION_RETURNS
        );

        log.info("Application {} returned for correction by {} to step {}",
                applicationNumber, actor, gatewayTarget);
    }

    // ---------- Terminal rejection ----------

    private void handleRejection(String applicationNumber, String actor, String comment) {
        CitizenApplication app = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElse(null);
        if (app == null) {
            return;
        }
        app.changeStatus(
                ApplicationStatus.REJECTED,
                WorkflowStep.SUBMISSION,
                WorkflowOutcome.REJECTED,
                app.getAssignedAgency(),
                app.getAssignedRole(),
                app.getAssignedOfficer(),
                comment != null && !comment.isBlank() ? comment : "Application rejected"
        );
        citizenApplicationRepository.save(app);
        log.info("Application {} terminally rejected by {}", applicationNumber, actor);
    }

    // ---------- Terminal outcome (engine reached a terminal end event) ----------

    /**
     * Resolves the terminal outcome of a completed custom-engine instance.
     * Returns {@link WorkflowAction#APPROVE}/{@link WorkflowAction#REJECT} when
     * the instance is COMPLETED and its final variables carry a determinable
     * outcome, otherwise empty so the caller falls back to the legacy
     * element/role inference (unchanged behaviour).
     *
     * <p>Only a COMPLETED instance is considered: a still-active instance (the
     * task merely moved the token to the next user task) must not be
     * terminalised. No value is guessed - a completed instance whose variables
     * carry none of the known outcome keys returns empty.</p>
     */
    private Optional<WorkflowAction> resolveTerminalAction(CitizenApplication app) {
        String instanceKey = app.getCustomInstanceKey();
        if (instanceKey == null || instanceKey.isBlank()) {
            return Optional.empty();
        }
        CustomWfInstance instance = customWfInstanceRepository
                .findByInstanceKey(instanceKey)
                .orElse(null);
        if (instance == null || instance.status() != CustomWfInstanceStatus.COMPLETED) {
            return Optional.empty();
        }
        Map<String, Object> vars = instance.variables();

        Object decision = vars.get("decision");
        if (decision instanceof String s && !s.isBlank()) {
            switch (s.trim().toUpperCase(Locale.ROOT)) {
                case "APPROVED", "APPROVE" -> {
                    return Optional.of(WorkflowAction.APPROVE);
                }
                case "REJECTED", "REJECT" -> {
                    return Optional.of(WorkflowAction.REJECT);
                }
                default -> {
                    // fall through to the boolean outcome keys
                }
            }
        }
        Optional<Boolean> approved = resolveBooleanVar(vars, "approved");
        if (approved.isPresent()) {
            return Optional.of(approved.get() ? WorkflowAction.APPROVE : WorkflowAction.REJECT);
        }
        Optional<Boolean> docValid = resolveBooleanVar(vars, "docValid");
        if (docValid.isPresent()) {
            return Optional.of(docValid.get() ? WorkflowAction.APPROVE : WorkflowAction.REJECT);
        }
        return Optional.empty();
    }

    /**
     * Applies a terminal APPROVE/REJECT to the citizen application, recording
     * status history via {@link CitizenApplicationService#changeStatus} so the
     * outcome is auditable. A duplicate state is treated as already-applied,
     * not an error.
     */
    private void handleTerminalOutcome(
            String applicationNumber,
            WorkflowAction action,
            String actor,
            String comment
    ) {
        CitizenApplication app = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElse(null);
        if (app == null) {
            log.warn("Custom domain bridge: application {} not found; cannot apply terminal outcome",
                    applicationNumber);
            return;
        }

        boolean approve = action == WorkflowAction.APPROVE;
        ApplicationStatus status = approve ? ApplicationStatus.APPROVED : ApplicationStatus.REJECTED;
        WorkflowStep step = approve ? WorkflowStep.ISSUANCE : WorkflowStep.SUPERVISOR_REVIEW;
        WorkflowOutcome outcome = approve ? WorkflowOutcome.APPROVED : WorkflowOutcome.REJECTED;

        try {
            citizenApplicationService.changeStatus(
                    app.getId(),
                    status,
                    step,
                    outcome,
                    actor,
                    app.getAssignedAgency(),
                    app.getAssignedRole(),
                    app.getAssignedOfficer(),
                    comment != null && !comment.isBlank()
                            ? comment
                            : (approve ? "Application approved" : "Application rejected")
            );
            log.info("Custom engine terminal outcome for application {}: {} (instance COMPLETED)",
                    applicationNumber, status);
        } catch (DuplicateWorkflowStateException ex) {
            log.info("Custom engine terminal outcome for application {} already applied ({}); no change",
                    applicationNumber, status);
        }
    }

    private Optional<Boolean> resolveBooleanVar(Map<String, Object> variables, String key) {
        if (variables == null) {
            return Optional.empty();
        }
        Object val = variables.get(key);
        if (val instanceof Boolean b) {
            return Optional.of(b);
        }
        if (val instanceof String s && !s.isBlank()) {
            return Optional.of(Boolean.parseBoolean(s));
        }
        return Optional.empty();
    }

    // ---------- Citizen resubmission ----------

    private void handleResubmission(
            String applicationNumber,
            String citizenUsername,
            String message,
            Map<String, Object> variables
    ) {
        String returnTo = variables != null
                ? String.valueOf(variables.getOrDefault("returnTo", "REVIEW"))
                : "REVIEW";

        WorkflowStep targetStep = switch (returnTo) {
            case "PAYMENT" -> WorkflowStep.PAYMENT;
            case "SUPERVISOR" -> WorkflowStep.SUPERVISOR_REVIEW;
            default -> WorkflowStep.DOCUMENT_VERIFICATION;
        };

        taskNoteService.recordResubmission(applicationNumber, citizenUsername, message, targetStep);
        log.info("Application {} resubmitted by {}; returning to {}",
                applicationNumber, citizenUsername, targetStep);
    }

    // ---------- Helpers (mirrored from WorkflowTaskService) ----------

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

    private String extractComment(Map<String, Object> variables) {
        if (variables == null) return null;
        Object c = variables.get("comment");
        if (c instanceof String s && !s.isBlank()) return s;
        Object r = variables.get("correctionReason");
        if (r instanceof String s && !s.isBlank()) return s;
        return null;
    }
}
