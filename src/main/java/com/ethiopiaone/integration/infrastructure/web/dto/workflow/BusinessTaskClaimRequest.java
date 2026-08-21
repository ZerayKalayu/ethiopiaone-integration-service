package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;

public record BusinessTaskClaimRequest(
        @NotBlank
        String assignee,
        String changedBy
) {
}
