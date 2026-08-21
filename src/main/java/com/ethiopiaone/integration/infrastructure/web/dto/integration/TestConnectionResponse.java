// infrastructure/web/dto/integration/TestConnectionResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.integration;

import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import java.util.UUID;

public record TestConnectionResponse(
        UUID integrationId,
        ConnectionStatus status,
        String message,
        long responseTimeMs
) {}