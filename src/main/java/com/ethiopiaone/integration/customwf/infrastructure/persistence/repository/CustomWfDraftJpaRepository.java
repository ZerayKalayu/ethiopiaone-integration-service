package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfDraftJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomWfDraftJpaRepository
        extends JpaRepository<CustomWfDraftJpaEntity, Long> {
}
