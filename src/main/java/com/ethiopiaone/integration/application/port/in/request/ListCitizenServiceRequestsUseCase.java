// application/port/in/request/ListCitizenServiceRequestsUseCase.java
package com.ethiopiaone.integration.application.port.in.request;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.util.List;

public interface ListCitizenServiceRequestsUseCase {
    List<ServiceRequest> listForCitizen(String keycloakUserId);
}