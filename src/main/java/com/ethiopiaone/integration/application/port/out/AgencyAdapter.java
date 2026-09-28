// application/port/out/AgencyAdapter.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.time.LocalDateTime;
import java.util.Map;

public interface AgencyAdapter {

    record AgencyResponse(
            boolean success,
            String externalReferenceId,
            Map<String, Object> responsePayload,
            LocalDateTime estimatedCompletionDate,
            String failureReason
    ) {}

    AgencyResponse forward(ServiceRequest request, ServiceIntegration config);
    boolean testConnection(ServiceIntegration config);
}