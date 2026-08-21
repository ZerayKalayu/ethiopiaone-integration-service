// application/service/CitizenProfileService.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.in.citizen.*;
import com.ethiopiaone.integration.application.port.out.CitizenProfileRepository;
import com.ethiopiaone.integration.domain.exception.CitizenProfileNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CitizenProfileService implements
        CreateCitizenProfileUseCase,
        UpdateCitizenProfileUseCase,
        GetCitizenProfileUseCase {

    private final CitizenProfileRepository repository;

    @Override
    @Transactional
    public CitizenProfile create(CreateCitizenProfileUseCase.Command command) {
        log.info("Creating citizen profile for keycloakUserId={}", command.keycloakUserId());

        if (repository.existsByNationalId(command.nationalId())) {
            throw new IllegalStateException(
                    "A profile with nationalId " + command.nationalId() + " already exists"
            );
        }

        CitizenProfile profile = CitizenProfile.create(
                command.keycloakUserId(),
                command.fullName(),
                command.nationalId(),
                command.phoneNumber(),
                command.email(),
                command.region(),
                command.city(),
                command.subcity(),
                command.dateOfBirth()
        );

        CitizenProfile saved = repository.save(profile);
        log.info("Citizen profile created id={}", saved.getId());
        return saved;
    }

    @Override
    @Transactional
    public CitizenProfile update(UpdateCitizenProfileUseCase.Command command) {
        log.info("Updating citizen profile for keycloakUserId={}", command.keycloakUserId());

        CitizenProfile existing = repository
                .findByKeycloakUserId(command.keycloakUserId())
                .orElseThrow(() -> new CitizenProfileNotFoundException(
                        "No profile found for user: " + command.keycloakUserId()
                ));

        CitizenProfile updated = existing.update(
                command.fullName(),
                command.phoneNumber(),
                command.region(),
                command.city(),
                command.subcity()
        );

        return repository.save(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public CitizenProfile getByKeycloakUserId(String keycloakUserId) {
        return repository
                .findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> new CitizenProfileNotFoundException(
                        "No profile found for user: " + keycloakUserId
                ));
    }
}