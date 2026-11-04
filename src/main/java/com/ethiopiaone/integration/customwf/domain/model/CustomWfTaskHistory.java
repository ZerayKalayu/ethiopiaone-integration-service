package com.ethiopiaone.integration.customwf.domain.model;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * An append-only record of a custom-engine user-task completion. Captures who
 * completed the task, when, and which values were submitted, so completions can
 * be audited without mutating the task row or the original application
 * {@code formData}.
 */
public record CustomWfTaskHistory(
        UUID id,
        Long taskId,
        String instanceKey,
        String elementId,
        String taskName,
        String businessKey,
        String formKey,
        String completedBy,
        LocalDateTime completedAt,
        Map<String, Object> variables,
        LocalDateTime recordedAt
) {}
