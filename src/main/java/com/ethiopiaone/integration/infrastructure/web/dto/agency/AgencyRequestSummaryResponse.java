// infrastructure/web/dto/agency/AgencyRequestSummaryResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.agency;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record AgencyRequestSummaryResponse(
        UUID id,
        String referenceNumber,
        UUID citizenProfileId,
        UUID serviceId,
        RequestStatus status,
        LocalDateTime submittedAt
) {}