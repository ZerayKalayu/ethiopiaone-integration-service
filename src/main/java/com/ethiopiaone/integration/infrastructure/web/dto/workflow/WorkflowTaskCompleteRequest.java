package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import java.util.Map;

public record WorkflowTaskCompleteRequest(
        Map<String, Object> variables,
        String changedBy
) {
}
