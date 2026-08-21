package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import java.time.Instant;

public record CitizenApplicationStatusResponse(
        String applicationId,
        String status,
        String message,
        Instant processedAt,
        String referenceNumber
) {
}