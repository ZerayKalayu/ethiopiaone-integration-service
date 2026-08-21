// application/port/in/request/GetServiceRequestUseCase.java
package com.ethiopiaone.integration.application.port.in.request;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.util.UUID;

public interface GetServiceRequestUseCase {

    // citizen can only fetch their own — ownership enforced in impl
    ServiceRequest getById(UUID requestId, String keycloakUserId);
}