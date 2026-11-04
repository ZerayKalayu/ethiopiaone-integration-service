package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.WorkflowTaskService;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskClaimRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskCompleteRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskWorklistResponse;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/workflows/tasks")
@RequiredArgsConstructor
public class WorkflowTaskController {

    private final WorkflowTaskService workflowTaskService;
    private final WorkflowWebMapper mapper;

    @GetMapping("/open")
    public ResponseEntity<List<WorkflowTaskResponse>> getOpenTasks() {
        return ResponseEntity.ok(
                mapper.toTaskResponses(workflowTaskService.getOpenTasks())
        );
    }

    @GetMapping("/worklist")
    public ResponseEntity<List<WorkflowTaskWorklistResponse>> getWorklist(
            @RequestParam(required = false) String assignee,
            @RequestParam(required = false) String applicationNumber,
            @RequestParam(required = false) String username
    ) {
        return ResponseEntity.ok(
                workflowTaskService.getWorklist(assignee, applicationNumber, username)
        );
    }

    @GetMapping("/{userTaskKey}")
    public ResponseEntity<WorkflowTaskResponse> getByKey(
            @PathVariable long userTaskKey
    ) {
        return ResponseEntity.ok(
                mapper.toTaskDetailResponse(workflowTaskService.getTaskByKey(userTaskKey))
        );
    }

    @PostMapping("/{userTaskKey}/claim")
    public ResponseEntity<WorkflowTaskResponse> claim(
            @PathVariable long userTaskKey,
            @Valid @RequestBody WorkflowTaskClaimRequest request
    ) {
        log.info("Claiming workflow task. userTaskKey={} assignee={}",
                userTaskKey, request.assignee());

        return ResponseEntity.ok(
                mapper.toTaskResponse(
                        workflowTaskService.claimTask(userTaskKey, request.assignee(), request.changedBy())
                )
        );
    }

    @PostMapping("/{userTaskKey}/complete")
    public ResponseEntity<WorkflowTaskResponse> complete(
            @PathVariable long userTaskKey,
            @RequestBody WorkflowTaskCompleteRequest request
    ) {
        log.info("Completing workflow task. userTaskKey={}", userTaskKey);

        String callerUsername = callerName();
        String changedBy = request.changedBy() != null && !request.changedBy().isBlank()
                ? request.changedBy() : callerUsername;

        return ResponseEntity.ok(
                mapper.toTaskResponse(
                        workflowTaskService.completeTask(
                                userTaskKey,
                                request.variables() != null
                                        ? request.variables()
                                        : java.util.Map.of(),
                                changedBy,
                                callerUsername
                        )
                )
        );
    }

    private String callerName() {
        return SecurityContextHolder.getContext().getAuthentication() != null
                ? SecurityContextHolder.getContext().getAuthentication().getName()
                : null;
    }
}
