package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.CitizenApplicationStatusHistoryRepository;
import com.ethiopiaone.integration.application.service.CitizenApplicationAccessGuard;
import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.application.service.workflow.CitizenWorkflowOrchestrationService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowTransitionService;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.CitizenApplicationStatusHistory;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.AllowedTransition;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowDiagramResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowProgressResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/citizen-applications")
@RequiredArgsConstructor
public class CitizenApplicationWorkflowController {

    private final CitizenWorkflowOrchestrationService orchestrationService;
    private final CitizenApplicationRepository citizenApplicationRepository;
    private final CitizenApplicationStatusHistoryRepository historyRepository;
    private final CitizenApplicationService citizenApplicationService;
    private final WorkflowTransitionService workflowTransitionService;
    private final CitizenApplicationAccessGuard accessGuard;

    @GetMapping("/{applicationNumber}/workflow/progress")
    public ResponseEntity<WorkflowProgressResponse> getWorkflowProgress(
            @PathVariable String applicationNumber
    ) {
        log.info("Fetching workflow progress. applicationNumber={}", applicationNumber);
        assertReadable(applicationNumber);
        return ResponseEntity.ok(orchestrationService.getWorkflowProgress(applicationNumber));
    }

    @GetMapping("/{applicationNumber}/workflow/diagram")
    public ResponseEntity<WorkflowDiagramResponse> getWorkflowDiagram(
            @PathVariable String applicationNumber
    ) {
        log.info("Fetching workflow diagram. applicationNumber={}", applicationNumber);
        assertReadable(applicationNumber);
        return ResponseEntity.ok(orchestrationService.getWorkflowDiagram(applicationNumber));
    }

    @GetMapping("/{applicationNumber}/workflow")
    public ResponseEntity<Map<String, Object>> getWorkflowState(
            @PathVariable String applicationNumber
    ) {
        log.info("Fetching workflow state. applicationNumber={}", applicationNumber);

        CitizenApplication application = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));

        accessGuard.assertCanRead(application);

        List<AllowedTransition> transitions = workflowTransitionService
                .getAllowedTransitions(application.getApplicationStatus(), application.getCurrentWorkflowStep());

        List<CitizenApplicationStatusHistory> historyEntities =
                historyRepository.findByApplicationNumber(applicationNumber);

        // LinkedHashMap, not Map.of: Map.of rejects null values and the first
        // entry legitimately has no fromStatus (and legacy rows can carry a
        // null step/outcome/changedBy), so Map.of would NPE on real data.
        List<Map<String, Object>> history = new ArrayList<>();
        for (int idx = 0; idx < historyEntities.size(); idx++) {
            CitizenApplicationStatusHistory h = historyEntities.get(idx);
            ApplicationStatus fromStatus = idx > 0
                    ? historyEntities.get(idx - 1).getApplicationStatus()
                    : null;
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("fromStatus", fromStatus != null ? fromStatus.name() : null);
            entry.put("toStatus", h.getApplicationStatus() != null ? h.getApplicationStatus().name() : null);
            entry.put("step", h.getWorkflowStep() != null ? h.getWorkflowStep().name() : null);
            entry.put("outcome", h.getWorkflowOutcome() != null ? h.getWorkflowOutcome().name() : null);
            entry.put("comment", h.getRemarks() != null ? h.getRemarks() : "");
            entry.put("changedBy", h.getChangedBy() != null ? h.getChangedBy() : "system");
            entry.put("changedAt", h.getStatusDateTime() != null ? h.getStatusDateTime().toString() : "");
            history.add(entry);
        }

        String updatedAt = !historyEntities.isEmpty()
                ? historyEntities.get(historyEntities.size() - 1).getStatusDateTime() != null
                    ? historyEntities.get(historyEntities.size() - 1).getStatusDateTime().toString()
                    : ""
                : application.getUpdatedAt() != null ? application.getUpdatedAt().toString() : "";

        List<Map<String, Object>> allowedTransitions = transitions.stream()
                .map(t -> {
                    WorkflowOutcome outcome = t.outcome();
                    String style = "primary";
                    if (outcome == WorkflowOutcome.REJECTED || outcome == WorkflowOutcome.FAILED) {
                        style = "danger";
                    } else if (outcome == WorkflowOutcome.RETURNED) {
                        style = "warning";
                    }
                    return Map.<String, Object>of(
                            "label", t.label(),
                            "toStatus", t.nextStatus().name(),
                            "toStep", t.nextStep().name(),
                            "outcome", t.outcome().name(),
                            "buttonStyle", style,
                            "requiresComment", t.requiresComment(),
                            "confirmMessage", t.confirmationMessage()
                    );
                })
                .toList();

        return ResponseEntity.ok(Map.<String, Object>of(
                "applicationId", application.getApplicationId() != null ? application.getApplicationId().toString() : "",
                "referenceNumber", application.getApplicationNumber() != null ? application.getApplicationNumber() : "",
                "serviceName", application.getServiceName() != null ? application.getServiceName() : "",
                "currentStatus", application.getApplicationStatus() != null ? application.getApplicationStatus().name() : "",
                "currentStep", application.getCurrentWorkflowStep() != null ? application.getCurrentWorkflowStep().name() : "",
                "stepOutcome", application.getCurrentWorkflowOutcome() != null ? application.getCurrentWorkflowOutcome().name() : "",
                "allowedTransitions", allowedTransitions,
                "history", history,
                "updatedAt", updatedAt
        ));
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/{applicationNumber}/transition")
    public ResponseEntity<Map<String, Object>> transitionWorkflow(
            @PathVariable String applicationNumber,
            @RequestBody Map<String, Object> request
    ) {
        log.info("Workflow transition. applicationNumber={}, request={}", applicationNumber, request);

        CitizenApplication application = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));

        String toStatus = (String) request.get("toStatus");
        String toStep = (String) request.get("toStep");
        String outcome = (String) request.get("outcome");
        String comment = (String) request.get("comment");
        String changedBy = (String) request.getOrDefault("changedBy", "admin");

        ApplicationStatus targetStatus = ApplicationStatus.valueOf(toStatus);
        WorkflowStep targetStep = WorkflowStep.valueOf(toStep);
        WorkflowOutcome targetOutcome = outcome != null ? WorkflowOutcome.valueOf(outcome) : null;

        citizenApplicationService.changeStatus(
                application.getId(),
                targetStatus,
                targetStep,
                targetOutcome,
                changedBy,
                null, null, null,
                comment
        );

        // Re-fetch after update
        return getWorkflowState(applicationNumber);
    }

    /**
     * Citizens may only read workflow data for their own applications; staff
     * and API-key callers are exempt (see {@link CitizenApplicationAccessGuard}).
     */
    private void assertReadable(String applicationNumber) {
        CitizenApplication application = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));
        accessGuard.assertCanRead(application);
    }
}
