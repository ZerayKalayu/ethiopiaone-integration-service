// infrastructure/persistence/adapter/CitizenProfileRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.CitizenProfileRepository;
import com.ethiopiaone.integration.domain.model.CitizenProfile;
import com.ethiopiaone.integration.infrastructure.persistence.repository.CitizenProfileJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CitizenProfileRepositoryAdapter implements CitizenProfileRepository {

    private final CitizenProfileJpaRepository jpaRepository;
    private final CitizenProfilePersistenceMapper mapper;

    @Override
    public CitizenProfile save(CitizenProfile profile) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(profile))
        );
    }

    @Override
    public Optional<CitizenProfile> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<CitizenProfile> findByKeycloakUserId(String keycloakUserId) {
        return jpaRepository.findByKeycloakUserId(keycloakUserId).map(mapper::toDomain);
    }

    @Override
    public boolean existsByNationalId(String nationalId) {
        return jpaRepository.existsByNationalId(nationalId);
    }
}