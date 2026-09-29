package com.ethiopiaone.integration.customwf.domain.model;

import java.time.LocalDateTime;

/**
 * A package-scoped override of the roles a user task is claimable by (V40).
 * Row-per-role, not a single role column: a task may be claimable by several
 * groups ({@code candidateGroups="RECEPTIONIST, SUPERVISOR"}). The override
 * rows for a {@code (packageId, elementId)} replace the BPMN set wholesale and
 * fall through to the parsed {@code candidateGroups} when absent.
 */
public record WfTaskRoleOverride(
        Long id,
        Long packageId,
        String elementId,
        String role,
        String reason,
        LocalDateTime createdAt
) {
}
