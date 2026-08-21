// infrastructure/web/dto/citizenapp/ApplicationStatusResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import java.time.LocalDateTime;

public record ApplicationStatusResponse(
        String referenceNumber,
        ApplicationStatus applicationStatus,
        LocalDateTime updatedAt
) {}