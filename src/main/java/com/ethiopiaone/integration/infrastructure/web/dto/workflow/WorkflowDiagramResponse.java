package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import java.util.List;
import java.util.Map;

public record WorkflowDiagramResponse(
        String bpmnXml,
        String bpmnProcessId,
        Long processInstanceKey,
        List<TaskState> tasks
) {
    public record TaskState(
            String elementId,
            String taskName,
            String state,
            String assignee
    ) {}
}
