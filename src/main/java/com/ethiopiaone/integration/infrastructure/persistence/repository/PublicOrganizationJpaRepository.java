package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicOrganizationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicOrganizationJpaRepository
        extends JpaRepository<PublicOrganizationJpaEntity, UUID> {

    List<PublicOrganizationJpaEntity> findAllByOrderByNameAsc();

    Optional<PublicOrganizationJpaEntity> findByCode(String code);

    boolean existsByCode(String code);
}
