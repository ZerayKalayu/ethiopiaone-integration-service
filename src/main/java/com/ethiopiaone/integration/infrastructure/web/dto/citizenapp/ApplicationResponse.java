package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;

import java.util.UUID;

// Response DTO
public record ApplicationResponse(
        String processedAt,
        ApplicationStatus status,
        UUID applicationId,
        String message,
        String referenceNumber
) {}
