package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfTaskHistoryJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CustomWfTaskHistoryJpaRepository
        extends JpaRepository<CustomWfTaskHistoryJpaEntity, UUID> {

    List<CustomWfTaskHistoryJpaEntity> findByTaskId(Long taskId);

    List<CustomWfTaskHistoryJpaEntity> findByInstanceKey(String instanceKey);

    List<CustomWfTaskHistoryJpaEntity> findByBusinessKey(String businessKey);
}
