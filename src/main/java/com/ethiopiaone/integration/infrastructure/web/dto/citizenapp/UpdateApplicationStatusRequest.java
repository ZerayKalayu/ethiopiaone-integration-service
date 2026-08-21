package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

public record UpdateApplicationStatusRequest(

        ApplicationStatus status,

        WorkflowStep workflowStep,

        WorkflowOutcome outcome,

        String changedBy,

        String assignedAgency,

        String assignedRole,

        String assignedOfficer,

        String remarks
) {}