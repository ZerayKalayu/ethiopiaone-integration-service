// infrastructure/web/dto/request/ServiceRequestResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.request;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public record ServiceRequestResponse(
        UUID id,
        UUID citizenProfileId,
        UUID serviceId,
        UUID serviceIntegrationId,
        String referenceNumber,
        RequestStatus status,
        Map<String, Object> submissionPayload,
        Map<String, Object> agencyResponse,
        String rejectionReason,
        LocalDateTime submittedAt,
        LocalDateTime resolvedAt,
        LocalDateTime estimatedCompletionDate
) {}