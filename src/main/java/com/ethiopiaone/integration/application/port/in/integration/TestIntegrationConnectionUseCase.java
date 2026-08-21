package com.ethiopiaone.integration.application.port.in.integration;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.enums.IntegrationType;

public interface TestIntegrationConnectionUseCase {

    record Command(
            IntegrationType integrationType,
            String baseUrl,
            String destinationPath,
            String clientId,
            AuthenticationType authType
    ) {}

    record Result(
            boolean success,
            String message,
            ConnectionStatus status
    ) {}

    Result test(Command command);
}