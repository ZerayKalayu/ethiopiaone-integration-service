package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record StartWorkflowInstanceRequest(
        @NotBlank
        String bpmnProcessId,
        String businessKey,
        Map<String, Object> variables
) {
}
