// infrastructure/web/dto/agency/ApproveRequestBody.java
package com.ethiopiaone.integration.infrastructure.web.dto.agency;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.Map;

public record ApproveRequestBody(

        @NotNull(message = "Agency response payload is required")
        Map<String, Object> agencyResponse,

        @NotNull(message = "Estimated completion date is required")
        LocalDateTime estimatedCompletionDate,

        String note
) {}