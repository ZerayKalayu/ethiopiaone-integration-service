package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import java.util.List;
import java.util.Map;
import java.util.UUID;

// Request DTO
public record ApplicationRequest(
        UUID applicationId,
        String applicationNumber,
        String citizenId,
        String serviceId,
        String serviceName,
        String serviceCategory,
        String submittedAt,
        String callbackUrl,
        Applicant applicant,
        Map<String, Object> formData,
        List<DocumentRef> documents
) {}
