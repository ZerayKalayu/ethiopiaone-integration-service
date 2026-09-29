package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfTaskRoleOverrideJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WfTaskRoleOverrideJpaRepository
        extends JpaRepository<WfTaskRoleOverrideJpaEntity, Long> {

    List<WfTaskRoleOverrideJpaEntity> findByPackageIdOrderByIdAsc(Long packageId);
}
