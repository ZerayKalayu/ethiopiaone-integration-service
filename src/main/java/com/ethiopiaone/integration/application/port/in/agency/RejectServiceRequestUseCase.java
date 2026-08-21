// application/port/in/agency/RejectServiceRequestUseCase.java
package com.ethiopiaone.integration.application.port.in.agency;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.util.UUID;

public interface RejectServiceRequestUseCase {

    record Command(
            UUID requestId,
            String officerKeycloakUserId,
            String rejectionReason
    ) {}

    ServiceRequest reject(Command command);
}