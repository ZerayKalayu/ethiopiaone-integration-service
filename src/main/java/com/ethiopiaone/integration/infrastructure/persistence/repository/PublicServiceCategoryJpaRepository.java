package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceCategoryJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PublicServiceCategoryJpaRepository
        extends JpaRepository<PublicServiceCategoryJpaEntity, UUID> {

    boolean existsByCode(String code);
}
