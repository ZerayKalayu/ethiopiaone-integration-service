// infrastructure/web/dto/request/ServiceRequestSummaryResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.request;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import java.time.LocalDateTime;
import java.util.UUID;

// lightweight list item — no payloads
public record ServiceRequestSummaryResponse(
        UUID id,
        String referenceNumber,
        UUID serviceId,
        RequestStatus status,
        LocalDateTime submittedAt,
        LocalDateTime estimatedCompletionDate
) {}