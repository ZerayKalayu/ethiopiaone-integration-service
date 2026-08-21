package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.service.workflow.CitizenWorkflowOrchestrationService;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowProgressResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/citizen-applications")
@RequiredArgsConstructor
public class CitizenApplicationWorkflowController {

    private final CitizenWorkflowOrchestrationService orchestrationService;

    @GetMapping("/{applicationNumber}/workflow/progress")
    public ResponseEntity<WorkflowProgressResponse> getWorkflowProgress(
            @PathVariable String applicationNumber
    ) {
        log.info("Fetching workflow progress. applicationNumber={}", applicationNumber);

        return ResponseEntity.ok(
                orchestrationService.getWorkflowProgress(applicationNumber)
        );
    }
}
