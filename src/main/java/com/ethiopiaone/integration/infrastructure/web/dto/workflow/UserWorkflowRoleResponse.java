package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import java.util.UUID;

public record UserWorkflowRoleResponse(
        UUID id,
        String username,
        String workflowRole,
        String displayName,
        String email,
        boolean active
) {
}
