// infrastructure/web/dto/request/SubmitServiceRequestRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

public record SubmitServiceRequestRequest(

        @NotNull(message = "Service ID is required")
        UUID serviceId,

        @NotNull(message = "Submission payload is required")
        Map<String, Object> submissionPayload
) {}