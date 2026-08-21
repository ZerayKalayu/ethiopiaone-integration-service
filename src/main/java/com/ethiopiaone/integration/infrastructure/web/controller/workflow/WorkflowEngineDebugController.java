package com.ethiopiaone.integration.infrastructure.web.controller.workflow;


import com.ethiopiaone.integration.domain.model.EngineUserTask;
import com.ethiopiaone.integration.infrastructure.workflow.camunda.ZeebeWorkflowEngineAdapter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Debug/diagnostic controller that talks directly to the Zeebe engine,
 * bypassing the PostgreSQL-backed persistence layer.
 * Useful for isolating whether an issue is in the engine adapter or
 * in the downstream persistence/business logic.
 *
 * NOTE: Consider removing or securing this endpoint before production —
 * it exposes raw engine data with no business-key resolution.
 */
@Slf4j
@RestController
@RequestMapping("/api/debug/workflow-engine")
@RequiredArgsConstructor
public class WorkflowEngineDebugController {

    private final ZeebeWorkflowEngineAdapter zeebeWorkflowEngineAdapter;

    /**
     * GET /api/debug/workflow-engine/process-instances/{processInstanceKey}/tasks
     *
     * Retrieves open (CREATED) user tasks directly from Zeebe for the given
     * process instance key. No PostgreSQL involved.
     */
    @GetMapping("/process-instances/{processInstanceKey}/tasks")
    public List<EngineUserTask> getOpenUserTasks(
            @PathVariable long processInstanceKey
    ) {
        log.info("Fetching open user tasks directly from Zeebe for processInstanceKey={}", processInstanceKey);
        return zeebeWorkflowEngineAdapter.findOpenUserTasks(processInstanceKey);
    }
}
