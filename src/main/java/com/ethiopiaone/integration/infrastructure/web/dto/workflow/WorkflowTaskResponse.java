package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public record WorkflowTaskResponse(
        UUID id,
        long userTaskKey,
        String elementId,
        String taskName,
        String businessKey,
        String assignee,
        WorkflowTaskState state,
        LocalDateTime createdAt,
        LocalDateTime claimedAt,
        LocalDateTime completedAt,
        String requiredRole,
        Map<String, Object> formSchema,
        Map<String, Object> context
) {
}
