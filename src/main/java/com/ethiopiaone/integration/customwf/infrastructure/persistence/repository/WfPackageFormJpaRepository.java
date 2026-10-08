package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfPackageFormJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WfPackageFormJpaRepository
        extends JpaRepository<WfPackageFormJpaEntity, WfPackageFormJpaEntity.Key> {

    List<WfPackageFormJpaEntity> findByPackageIdOrderByFormIdAsc(Long packageId);
}
