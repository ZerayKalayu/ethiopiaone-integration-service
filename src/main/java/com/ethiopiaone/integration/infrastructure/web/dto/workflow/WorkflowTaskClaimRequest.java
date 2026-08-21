package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;

public record WorkflowTaskClaimRequest(
        @NotBlank
        String assignee,
        String changedBy
) {
}
