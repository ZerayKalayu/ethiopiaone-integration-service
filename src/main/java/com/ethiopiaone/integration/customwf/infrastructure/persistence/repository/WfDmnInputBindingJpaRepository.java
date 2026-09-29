package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfDmnInputBindingJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WfDmnInputBindingJpaRepository
        extends JpaRepository<WfDmnInputBindingJpaEntity, Long> {

    List<WfDmnInputBindingJpaEntity> findByPackageIdOrderByIdAsc(Long packageId);
}
