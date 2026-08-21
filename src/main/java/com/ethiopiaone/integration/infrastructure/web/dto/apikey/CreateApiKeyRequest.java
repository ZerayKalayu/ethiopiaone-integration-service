// infrastructure/web/dto/apikey/CreateApiKeyRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.apikey;

import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record CreateApiKeyRequest(

        @NotBlank
        String name,

        @NotBlank
        String consumerService,

        @NotBlank
        String agencyCode,

        @NotNull
        ApiKeyEnvironment environment,

        String clientId,

        String clientSecret,

        LocalDateTime expiresAt

) {}