// application/port/in/integration/EnableDisableIntegrationUseCase.java
package com.ethiopiaone.integration.application.port.in.integration;

import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import java.util.UUID;

public interface EnableDisableIntegrationUseCase {
    ServiceIntegration toggle(UUID integrationId);
}