// infrastructure/web/dto/request/CancelServiceRequestRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record CancelServiceRequestRequest(

        @NotBlank(message = "Cancellation reason is required")
        String reason
) {}