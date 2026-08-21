package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import java.util.Map;

public record BusinessTaskCompleteRequest(
        Map<String, Object> variables,
        String changedBy,
        String comment
) {
}
