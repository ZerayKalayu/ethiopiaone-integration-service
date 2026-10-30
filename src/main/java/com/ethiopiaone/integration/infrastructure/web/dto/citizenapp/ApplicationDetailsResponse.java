package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ApplicationDetailsResponse(
        UUID applicationId,

        String referenceNumber,

        ApplicationStatus applicationStatus,

        UUID serviceId,
        String serviceName,
        String serviceCategory,
        String serviceType,

        ApplicantInfoResponse applicant,

        List<DocumentResponse> documents,

        Map<String, Object> serviceFormData,

        LocalDateTime submittedAt,

        LocalDateTime updatedAt,

        String correctionRequestedBy,
        LocalDateTime correctionRequestedAt,
        String correctionMessage,
        Integer correctionCount,
        Integer maxCorrections,

        String engineType,
        String customInstanceKey,

        /**
         * V102: the form row this application was submitted against. Review
         * reads that exact version ({@code GET /api/v1/forms/{id}}) instead of
         * whatever is published now; null for legacy rows, which fall back to
         * the live form.
         */
        Long formDefinitionId,
        Integer formVersion

) {}