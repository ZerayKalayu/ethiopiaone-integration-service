package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTokenState;

import java.time.LocalDateTime;

/**
 * A single token in a process instance. One token per active element position;
 * parallel splits create multiple tokens, parallel joins correlate by branch.
 */
public record CustomWfToken(
        Long id,
        Long instanceId,
        String elementId,
        String elementType,
        String taskName,
        String candidateGroups,
        String jobType,
        CustomWfTokenState state,
        String branchId,
        LocalDateTime arrivedAt,
        LocalDateTime completedAt
) {

    public static CustomWfToken arrivedBy(
            Long instanceId,
            String elementId,
            String elementType,
            String taskName,
            String candidateGroups,
            String jobType,
            String branchId
    ) {
        return new CustomWfToken(null, instanceId, elementId, elementType, taskName,
                candidateGroups, jobType, CustomWfTokenState.ACTIVE, branchId, LocalDateTime.now(), null);
    }

    public CustomWfToken withCompleted() {
        return new CustomWfToken(id, instanceId, elementId, elementType, taskName,
                candidateGroups, jobType, CustomWfTokenState.COMPLETED, branchId, arrivedAt, LocalDateTime.now());
    }
}