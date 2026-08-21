// infrastructure/web/dto/citizenapp/ApplicationSubmittedResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;

import java.time.LocalDateTime;

public record ApplicationSubmittedResponse(
        String applicationNumber,
        ApplicationStatus applicationStatus,
        String serviceName,
        String serviceCategory,
        LocalDateTime submittedAt,
        String message
) {
    public static ApplicationSubmittedResponse of(
            String referenceNumber,
            ApplicationStatus status,
            String serviceName,
            String serviceCategory,
            LocalDateTime submittedAt
    ) {
        return new ApplicationSubmittedResponse(
                referenceNumber,
                status,
                serviceName,
                serviceCategory,
                submittedAt,
                "Application received successfully. " +
                        "Use applicationNumber to track your applicationStatus."
        );
    }
}