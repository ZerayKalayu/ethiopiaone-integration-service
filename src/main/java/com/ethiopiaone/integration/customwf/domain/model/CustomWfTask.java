package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * A user task surfaced from an active token on a USER_TASK element. The token
 * remains ACTIVE until the task is completed, at which point the engine advances.
 *
 * <p>{@code priority} follows the Camunda 0-100 scale (higher = more urgent,
 * default 50). It is seeded from the node's candidateGroups at creation time;
 * tasks with equal priority are executed FIFO by {@code createdAt}.</p>
 */
public record CustomWfTask(
        Long id,
        Long instanceId,
        Long tokenId,
        String elementId,
        String taskName,        String candidateGroups,
        String formId,
        String formKey,
        String assignee,
        CustomWfTaskState state,
        int priority,
        LocalDateTime createdAt,
        LocalDateTime claimedAt,
        LocalDateTime completedAt
) {

    public static final int DEFAULT_PRIORITY = 50;
    public static final int HIGH_PRIORITY = 75;
    public static final int LOW_PRIORITY = 25;

    public static CustomWfTask create(
            Long instanceId,
            Long tokenId,
            String elementId,
            String taskName,
            String candidateGroups,
            String formId,
            String formKey
    ) {
        return new CustomWfTask(null, instanceId, tokenId, elementId, taskName, candidateGroups, formId,
                formKey,
                null, CustomWfTaskState.CREATED, priorityFor(candidateGroups),
                LocalDateTime.now(), null, null);
    }

    public CustomWfTask withAssigneed(String assignee) {
        return new CustomWfTask(id, instanceId, tokenId, elementId, taskName, candidateGroups, formId, formKey, assignee, CustomWfTaskState.ASSIGNED, priority, createdAt, LocalDateTime.now(), null);
    }

    public CustomWfTask withCompleted(String assignee) {
        return new CustomWfTask(id, instanceId, tokenId, elementId, taskName, candidateGroups, formId, formKey, assignee, CustomWfTaskState.COMPLETED, priority, createdAt, claimedAt, LocalDateTime.now());
    }

    /**
     * Seeds the initial priority from the comma-joined candidate groups.
     * Highest match wins: SUPERVISOR/PAYMENT_OFFICER = 75 (High),
     * REVIEWER = 50 (Medium), RECEPTIONIST/CITIZEN = 25 (Low),
     * unknown/absent = 50 (Camunda default).
     */
    public static int priorityFor(String candidateGroups) {
        if (candidateGroups == null || candidateGroups.isBlank()) {
            return DEFAULT_PRIORITY;
        }
        int priority = DEFAULT_PRIORITY;
        for (String raw : candidateGroups.split(",")) {
            String group = raw.trim().toUpperCase(Locale.ROOT);
            if (group.equals("SUPERVISOR") || group.equals("PAYMENT_OFFICER")) {
                priority = Math.max(priority, HIGH_PRIORITY);
            } else if (group.equals("REVIEWER")) {
                priority = Math.max(priority, DEFAULT_PRIORITY);
            } else if (group.equals("RECEPTIONIST") || group.equals("CITIZEN")) {
                priority = Math.max(priority, LOW_PRIORITY);
            }
        }
        return priority;
    }
}
