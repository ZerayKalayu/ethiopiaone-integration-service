// application/port/in/citizen/GetCitizenProfileUseCase.java
package com.ethiopiaone.integration.application.port.in.citizen;

import com.ethiopiaone.integration.domain.model.CitizenProfile;

public interface GetCitizenProfileUseCase {
    CitizenProfile getByKeycloakUserId(String keycloakUserId);
}