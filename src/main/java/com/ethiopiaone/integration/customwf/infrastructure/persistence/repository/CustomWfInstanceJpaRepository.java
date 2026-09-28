package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfInstanceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomWfInstanceJpaRepository
        extends JpaRepository<CustomWfInstanceJpaEntity, Long> {

    Optional<CustomWfInstanceJpaEntity> findByInstanceKey(String instanceKey);

    List<CustomWfInstanceJpaEntity> findByStatusOrderByStartedAtDesc(String status);

    long countByDefinitionId(Long definitionId);
}