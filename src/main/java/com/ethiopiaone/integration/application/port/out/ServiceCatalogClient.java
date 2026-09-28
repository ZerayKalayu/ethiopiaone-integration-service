// application/port/out/ServiceCatalogClient.java
package com.ethiopiaone.integration.application.port.out;

import java.util.Optional;
import java.util.UUID;

public interface ServiceCatalogClient {

    record ServiceSummary(
            UUID id,
            String name,
            String status,       // "ACTIVE", "INACTIVE", "DISABLED"
            String categoryName,
            String officeName,
            int processingDays
    ) {}

    Optional<ServiceSummary> findServiceById(UUID serviceId);
    boolean isServiceActive(UUID serviceId);
}