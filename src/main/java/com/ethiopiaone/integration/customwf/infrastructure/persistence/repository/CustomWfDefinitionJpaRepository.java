package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfDefinitionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomWfDefinitionJpaRepository
        extends JpaRepository<CustomWfDefinitionJpaEntity, Long> {

    List<CustomWfDefinitionJpaEntity> findByDefinitionKeyOrderByVersionDesc(String definitionKey);

    Optional<CustomWfDefinitionJpaEntity> findFirstByDefinitionKeyAndActiveTrueOrderByVersionDesc(
            String definitionKey);
}