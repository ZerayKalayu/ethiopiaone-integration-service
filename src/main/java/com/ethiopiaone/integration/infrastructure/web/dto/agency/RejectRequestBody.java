// infrastructure/web/dto/agency/RejectRequestBody.java
package com.ethiopiaone.integration.infrastructure.web.dto.agency;

import jakarta.validation.constraints.NotBlank;

public record RejectRequestBody(

        @NotBlank(message = "Rejection reason is required")
        String rejectionReason
) {}