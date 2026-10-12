package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.CitizenWorkflowOrchestrationService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowTaskService;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.BusinessTaskClaimRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.BusinessTaskCompleteRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskResponse;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/workflows/applications/{applicationNumber}/tasks")
@RequiredArgsConstructor
public class WorkflowBusinessTaskController {

    private final WorkflowTaskService workflowTaskService;
    private final CitizenWorkflowOrchestrationService orchestrationService;
    private final WorkflowWebMapper mapper;

    @GetMapping("/open")
    public ResponseEntity<List<WorkflowTaskResponse>> getOpenTasks(
            @PathVariable String applicationNumber
    ) {
        return ResponseEntity.ok(
                mapper.toTaskResponses(
                        workflowTaskService.getOpenTasksForApplication(applicationNumber)
                )
        );
    }

    @GetMapping("/sync")
    public ResponseEntity<List<WorkflowTaskResponse>> syncTasks(
            @PathVariable String applicationNumber
    ) {
        // Reconcile the legacy mirror (a no-op for custom-engine applications),
        // then return the full open-task set from the facade so both engines see
        // a consistent list.
        orchestrationService.syncOpenTasksForApplication(applicationNumber);

        return ResponseEntity.ok(
                mapper.toTaskResponses(
                        workflowTaskService.getOpenTasksForApplication(applicationNumber)
                )
        );
    }

    @PostMapping("/{elementId}/claim")
    public ResponseEntity<WorkflowTaskResponse> claim(
            @PathVariable String applicationNumber,
            @PathVariable String elementId,
            @Valid @RequestBody BusinessTaskClaimRequest request
    ) {
        log.info("Claiming business task. applicationNumber={} elementId={} assignee={}",
                applicationNumber, elementId, request.assignee());

        return ResponseEntity.ok(
                mapper.toTaskResponse(
                        workflowTaskService.claimTaskByElementId(
                                applicationNumber,
                                elementId,
                                request.assignee(),
                                request.changedBy()
                        )
                )
        );
    }

    @PostMapping("/{elementId}/complete")
    public ResponseEntity<WorkflowTaskResponse> complete(
            @PathVariable String applicationNumber,
            @PathVariable String elementId,
            @RequestBody BusinessTaskCompleteRequest request
    ) {
        log.info("Completing business task. applicationNumber={} elementId={}",
                applicationNumber, elementId);

        return ResponseEntity.ok(
                mapper.toTaskResponse(
                        workflowTaskService.completeTaskByElementId(
                                applicationNumber,
                                elementId,
                                request.variables() != null
                                        ? request.variables()
                                        : java.util.Map.of(),
                                request.changedBy(),
                                request.comment(),
                                request.decision(),
                                request.correctionReason()
                        )
                )
        );
    }

    @PostMapping("/Citizen_Resubmit/resubmit")
    public ResponseEntity<WorkflowTaskResponse> citizenResubmit(
            @PathVariable String applicationNumber,
            @RequestBody CitizenResubmitRequest request
    ) {
        log.info("Citizen resubmission. applicationNumber={} returnTo={}",
                applicationNumber, request.returnTo());

        return ResponseEntity.ok(
                mapper.toTaskResponse(
                        workflowTaskService.citizenResubmit(
                                applicationNumber,
                                request.username() != null ? request.username() : "citizen",
                                request.returnTo(),
                                request.message()
                        )
                )
        );
    }

    public record CitizenResubmitRequest(
            String username,
            String returnTo,
            String message
    ) {
    }
}
