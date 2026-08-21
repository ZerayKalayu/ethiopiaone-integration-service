// application/port/in/citizen/UpdateCitizenProfileUseCase.java
package com.ethiopiaone.integration.application.port.in.citizen;

import com.ethiopiaone.integration.domain.model.CitizenProfile;

public interface UpdateCitizenProfileUseCase {

    record Command(
            String keycloakUserId,   // used to locate the profile
            String fullName,
            String phoneNumber,
            String region,
            String city,
            String subcity
    ) {}

    CitizenProfile update(Command command);
}