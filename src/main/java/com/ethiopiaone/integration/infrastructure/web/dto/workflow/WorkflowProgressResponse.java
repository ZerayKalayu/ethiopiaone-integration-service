package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;

import java.util.List;

public record WorkflowProgressResponse(
        String applicationNumber,
        ApplicationStatus applicationStatus,
        WorkflowStep workflowStep,
        WorkflowOutcome workflowOutcome,
        WorkflowDefinitionResponse definition,
        WorkflowInstanceResponse instance,
        List<WorkflowTaskResponse> tasks,
        List<AllowedTransition> allowedTransitions
) {
}
