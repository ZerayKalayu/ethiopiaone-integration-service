package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfPackageDmnJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WfPackageDmnJpaRepository
        extends JpaRepository<WfPackageDmnJpaEntity, WfPackageDmnJpaEntity.Key> {

    List<WfPackageDmnJpaEntity> findByPackageIdOrderByDmnIdAsc(Long packageId);
}
