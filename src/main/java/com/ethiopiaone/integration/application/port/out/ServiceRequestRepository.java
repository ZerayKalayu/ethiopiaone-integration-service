// application/port/out/ServiceRequestRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceRequestRepository {
    ServiceRequest save(ServiceRequest request);
    Optional<ServiceRequest> findById(UUID id);
    List<ServiceRequest> findByCitizenProfileId(UUID citizenProfileId);
    List<ServiceRequest> findByStatus(RequestStatus status);
    List<ServiceRequest> findByServiceIntegrationId(UUID integrationId);
}