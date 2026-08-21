// application/port/in/request/CancelServiceRequestUseCase.java
package com.ethiopiaone.integration.application.port.in.request;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.util.UUID;

public interface CancelServiceRequestUseCase {

    record Command(
            UUID requestId,
            String keycloakUserId,   // ownership check
            String reason
    ) {}

    ServiceRequest cancel(Command command);
}