// infrastructure/web/dto/citizen/CitizenProfileResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizen;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record CitizenProfileResponse(
        UUID id,
        String keycloakUserId,
        String fullName,
        String nationalId,
        String phoneNumber,
        String email,
        String region,
        String city,
        String subcity,
        LocalDate dateOfBirth,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}