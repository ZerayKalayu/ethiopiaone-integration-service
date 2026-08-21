// application/port/in/agency/ReviewServiceRequestUseCase.java
package com.ethiopiaone.integration.application.port.in.agency;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.util.List;
import java.util.UUID;

public interface ReviewServiceRequestUseCase {

    // list all requests pending human review
    List<ServiceRequest> listPendingReview();

    // fetch full detail for one request
    ServiceRequest getForReview(UUID requestId);
}