package com.ethiopiaone.integration.domain.model;

import java.util.List;

/**
 * A user task on the workflow engine. {@code state} is the engine's own
 * value (CREATED/ASSIGNED/COMPLETED/CANCELED); {@code completionDate} is set
 * when the task has been completed.
 */
public record EngineUserTask(
        long key,
        String elementId,
        String bpmnProcessId,
        long processInstanceKey,
        String assignee,
        String state,
        String creationDate,
        String completionDate,
        List<String> candidateGroups
) {
}
