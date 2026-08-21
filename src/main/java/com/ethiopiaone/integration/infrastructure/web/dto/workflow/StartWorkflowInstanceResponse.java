package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

public record StartWorkflowInstanceResponse(
        long processInstanceKey,
        long processDefinitionKey,
        String bpmnProcessId,
        int version
) {
}
