// infrastructure/web/dto/agency/AgencyRequestDetailResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.agency;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public record AgencyRequestDetailResponse(
        UUID id,
        String referenceNumber,
        UUID citizenProfileId,
        UUID serviceId,
        RequestStatus status,
        Map<String, Object> submissionPayload,
        Map<String, Object> agencyResponse,
        String rejectionReason,
        LocalDateTime submittedAt,
        LocalDateTime resolvedAt,
        LocalDateTime estimatedCompletionDate
) {}