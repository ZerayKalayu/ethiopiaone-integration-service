package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;

public record AllowedTransition(

        WorkflowAction action,

        String label,

        ApplicationStatus nextStatus,

        WorkflowStep nextStep,

        WorkflowOutcome outcome,

        String buttonStyle,

        boolean requiresComment,

        String confirmationMessage

) {
}