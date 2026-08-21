package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import java.time.Instant;
import java.util.UUID;

public record ApplicationStatusCallback(
        UUID applicationId,
        String referenceNumber,
        String status,
        String reviewComment,
        String message,
        Instant processedAt
) {}
