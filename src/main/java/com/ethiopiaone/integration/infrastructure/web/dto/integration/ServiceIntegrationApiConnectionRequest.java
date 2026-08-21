package com.ethiopiaone.integration.infrastructure.web.dto.integration;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;

public record ServiceIntegrationApiConnectionRequest(

        IntegrationType integrationType,
        String baseUrl,
        String apiVersion,
        int timeoutSeconds,
        ContentType contentType,

        AuthenticationType authType,

        String apiKey,
        String apiSecret,
        String clientId,
        String clientSecret,

        String tokenUrl,
        String username,
        String password,

        String httpMethod,
        String destinationPath,

        String headersJson
) {}

