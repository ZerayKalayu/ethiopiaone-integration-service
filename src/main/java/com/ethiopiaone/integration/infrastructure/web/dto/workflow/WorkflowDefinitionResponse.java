package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import java.time.LocalDateTime;
import java.util.UUID;

public record WorkflowDefinitionResponse(
        UUID id,
        String bpmnProcessId,
        Long processDefinitionKey,
        Integer version,
        String resourceName,
        LocalDateTime deployedAt
) {
}
