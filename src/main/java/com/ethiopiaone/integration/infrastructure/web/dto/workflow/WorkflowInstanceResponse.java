package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import com.ethiopiaone.integration.domain.enums.WorkflowInstanceStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record WorkflowInstanceResponse(
        UUID id,
        long processInstanceKey,
        String bpmnProcessId,
        long processDefinitionKey,
        String businessKey,
        WorkflowInstanceStatus status,
        LocalDateTime startedAt,
        LocalDateTime endedAt
) {
}
