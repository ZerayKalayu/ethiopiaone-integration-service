// infrastructure/web/dto/serviceapplication/ServiceApplicationSubmittedResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication;

import java.time.LocalDateTime;

public record ServiceApplicationSubmittedResponse(
        String paymentReference,
        String message,
        LocalDateTime submittedAt
) {
    public static ServiceApplicationSubmittedResponse of(String paymentReference) {
        return new ServiceApplicationSubmittedResponse(
                paymentReference,
                "Application received and recorded successfully.",
                LocalDateTime.now()
        );
    }
}