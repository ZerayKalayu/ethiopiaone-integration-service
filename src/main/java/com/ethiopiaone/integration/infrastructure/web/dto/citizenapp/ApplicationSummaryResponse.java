package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;

import java.time.LocalDateTime;

public record ApplicationSummaryResponse(

        String referenceNumber,

        String serviceName,

        String applicantName,

        ApplicationStatus applicationStatus,

        LocalDateTime submittedAt

) {}