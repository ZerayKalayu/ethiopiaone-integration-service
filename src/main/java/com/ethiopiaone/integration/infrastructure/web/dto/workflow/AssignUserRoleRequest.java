package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;

public record AssignUserRoleRequest(
        @NotBlank(message = "username is required")
        String username,

        @NotBlank(message = "workflowRole is required")
        String workflowRole,

        String displayName,

        String email
) {
}
