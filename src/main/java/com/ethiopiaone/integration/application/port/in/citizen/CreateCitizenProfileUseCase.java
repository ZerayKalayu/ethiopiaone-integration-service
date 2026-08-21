// application/port/in/citizen/CreateCitizenProfileUseCase.java
package com.ethiopiaone.integration.application.port.in.citizen;

import com.ethiopiaone.integration.domain.model.CitizenProfile;
import java.time.LocalDate;

public interface CreateCitizenProfileUseCase {

    record Command(
            String keycloakUserId,
            String fullName,
            String nationalId,
            String phoneNumber,
            String email,
            String region,
            String city,
            String subcity,
            LocalDate dateOfBirth
    ) {}

    CitizenProfile create(Command command);
}