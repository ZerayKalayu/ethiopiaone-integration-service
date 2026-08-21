// application/port/in/agency/ApproveServiceRequestUseCase.java
package com.ethiopiaone.integration.application.port.in.agency;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public interface ApproveServiceRequestUseCase {

    record Command(
            UUID requestId,
            String officerKeycloakUserId,
            Map<String, Object> agencyResponse,
            LocalDateTime estimatedCompletionDate,
            String note
    ) {}

    ServiceRequest approve(Command command);
}