package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import jakarta.validation.constraints.NotNull;

public record WorkflowTransitionRequest(

        @NotNull
        WorkflowAction action,

        String comment,

        String changedBy,

        String assignedAgency,

        String assignedRole,

        String assignedOfficer

) {
}