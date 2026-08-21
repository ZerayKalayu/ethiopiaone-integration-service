package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApplicationStatusUpdateResponse(
        String applicationNumber,
        UUID applicationId,

        ApplicationStatus applicationStatus,
        WorkflowStep currentWorkflowStep,

        String assignedAgency,

        String assignedRole,

        String assignedOfficer,

        LocalDateTime updatedAt

) {}