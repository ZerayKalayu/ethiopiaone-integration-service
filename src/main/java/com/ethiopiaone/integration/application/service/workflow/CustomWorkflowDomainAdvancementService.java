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

import java.util.Arrays;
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
