package com.ethiopiaone.integration.infrastructure.web.controller.workflow;


import com.ethiopiaone.integration.infrastructure.web.dto.workflow.TaskDto;
import io.camunda.zeebe.client.ZeebeClient;
import io.camunda.zeebe.client.api.search.response.SearchQueryResponse;
import io.camunda.zeebe.client.api.search.response.UserTask;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Reads and mutates user tasks directly against the Zeebe/Camunda engine —
 * no local persistence layer. Intentional simplification for this project:
 * the engine is treated as the single source of truth for task state,
 * rather than mirroring it into Postgres.
 */
@RestController
@RequestMapping("/api/tasks")
public class CamundaUserTaskController {

    private final ZeebeClient zeebeClient;

    public CamundaUserTaskController(ZeebeClient zeebeClient) {
        this.zeebeClient = zeebeClient;
    }

    // GET /api/tasks -> all open (CREATED) user tasks
    @GetMapping
    public List<TaskDto> listOpenTasks() {
        SearchQueryResponse<UserTask> result = zeebeClient.newUserTaskQuery()
                .filter(f -> f.state("CREATED"))
                .send()
                .join();

        return result.items().stream()
                .map(this::toDto)
                .toList();
    }

    @GetMapping(params = "assignee")
    public List<TaskDto> listTasksForAssignee(@RequestParam String assignee) {
        SearchQueryResponse<UserTask> result = zeebeClient.newUserTaskQuery()
                .filter(f -> f.state("CREATED").assignee(assignee))
                .send()
                .join();

        return result.items().stream()
                .map(this::toDto)
                .toList();
    }

    @PostMapping("/{userTaskKey}/claim")
    public void claim(@PathVariable long userTaskKey, @RequestParam String assignee) {
        zeebeClient.newUserTaskAssignCommand(userTaskKey)
                .assignee(assignee)
                .send()
                .join();
    }

    @PostMapping("/{userTaskKey}/complete")
    public void complete(@PathVariable long userTaskKey,
                         @RequestBody Map<String, Object> variables) {
        zeebeClient.newUserTaskCompleteCommand(userTaskKey)
                .variables(variables)
                .send()
                .join();
    }

    private TaskDto toDto(UserTask t) {
        return new TaskDto(
                t.getKey(),
                t.getElementId(),   // no getName() on this UserTask — elementId doubles as the label
                t.getElementId(),
                t.getProcessInstanceKey(),
                t.getBpmnProcessId(),
                t.getAssignee(),
                t.getState()
        );
    }
}
