// application/port/out/CitizenProfileRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.CitizenProfile;
import java.util.Optional;
import java.util.UUID;

public interface CitizenProfileRepository {
    CitizenProfile save(CitizenProfile profile);
    Optional<CitizenProfile> findById(UUID id);
    Optional<CitizenProfile> findByKeycloakUserId(String keycloakUserId);
    boolean existsByNationalId(String nationalId);
}