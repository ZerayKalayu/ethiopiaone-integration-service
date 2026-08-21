package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ServiceWorkflowBindingRequest(
        @NotNull UUID serviceId,
        String serviceName,
        String serviceCategory,
        @NotBlank String bpmnProcessId
) {
}
