package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An open user task enriched with the business context of the citizen
 * application it belongs to, for the officials' worklist boards. engineType
 * distinguishes Camunda-backed tasks ("CAMUNDA") from isolated custom-engine
 * tasks ("CUSTOM"); instanceKey is only populated for custom tasks.
 */
public record WorkflowTaskWorklistResponse(
        UUID id,
        long userTaskKey,
        long processInstanceKey,
        String elementId,
        String taskName,
        String businessKey,
        String assignee,
        String requiredRole,
        WorkflowTaskState state,
        LocalDateTime createdAt,
        LocalDateTime claimedAt,
        String serviceName,
        String serviceCategory,
        String applicantFullName,
        ApplicationStatus applicationStatus,
        String engineType,
        String instanceKey
) {
}
