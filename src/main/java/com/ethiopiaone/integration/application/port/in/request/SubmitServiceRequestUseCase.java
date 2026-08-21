// application/port/in/request/SubmitServiceRequestUseCase.java
package com.ethiopiaone.integration.application.port.in.request;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.util.Map;
import java.util.UUID;

public interface SubmitServiceRequestUseCase {

    record Command(
            String keycloakUserId,            // resolved to CitizenProfile internally
            UUID serviceId,                   // logical ref to service-catalog
            Map<String, Object> submissionPayload
    ) {}

    ServiceRequest submit(Command command);
}