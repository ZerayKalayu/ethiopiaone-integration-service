package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfInstanceTransitionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomWfInstanceTransitionJpaRepository
        extends JpaRepository<CustomWfInstanceTransitionJpaEntity, Long> {

    List<CustomWfInstanceTransitionJpaEntity> findByInstanceKeyOrderByOccurredAtAsc(String instanceKey);
}
