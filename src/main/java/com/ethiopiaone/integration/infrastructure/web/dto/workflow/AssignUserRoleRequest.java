package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;

public record AssignUserRoleRequest(
        @NotBlank(message = "username is required")
        String username,

        @NotBlank(message = "workflowRole is required")
        String workflowRole,

        String displayName,

        String email,

        /**
         * The user's password, in plain text. Required only when the username
         * does not exist yet - adding a role to an existing user reuses the
         * hash already on their rows unless a new password is supplied here.
         */
        String password
) {
}
