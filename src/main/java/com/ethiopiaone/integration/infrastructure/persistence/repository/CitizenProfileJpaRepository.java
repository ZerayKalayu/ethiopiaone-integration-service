// infrastructure/persistence/repository/CitizenProfileJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenProfileJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CitizenProfileJpaRepository
        extends JpaRepository<CitizenProfileJpaEntity, UUID> {

    Optional<CitizenProfileJpaEntity> findByKeycloakUserId(String keycloakUserId);

    boolean existsByNationalId(String nationalId);
}