// application/port/out/IntegrationEventPublisher.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.event.ServiceRequestStatusChangedEvent;
import com.ethiopiaone.integration.domain.event.ServiceRequestSubmittedEvent;

public interface IntegrationEventPublisher {
    void publishRequestSubmitted(ServiceRequestSubmittedEvent event);
    void publishStatusChanged(ServiceRequestStatusChangedEvent event);
}