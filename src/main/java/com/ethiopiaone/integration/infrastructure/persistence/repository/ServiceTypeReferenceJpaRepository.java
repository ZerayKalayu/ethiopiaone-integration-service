package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceTypeReferenceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ServiceTypeReferenceJpaRepository
        extends JpaRepository<ServiceTypeReferenceJpaEntity, UUID> {

    List<ServiceTypeReferenceJpaEntity> findByServiceCategoryAndEnabledTrueOrderBySortOrderAsc(
            String serviceCategory);

    List<ServiceTypeReferenceJpaEntity> findByEnabledTrueOrderByServiceCategoryAscSortOrderAsc();
}
