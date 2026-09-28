package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfTaskJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomWfTaskJpaRepository
        extends JpaRepository<CustomWfTaskJpaEntity, Long> {

    List<CustomWfTaskJpaEntity> findByStateOrderByCreatedAtAsc(String state);

    List<CustomWfTaskJpaEntity> findByInstanceKeyOrderByCreatedAtAsc(String instanceKey);

    List<CustomWfTaskJpaEntity> findByInstanceKeyAndStateOrderByCreatedAtAsc(String instanceKey, String state);

    List<CustomWfTaskJpaEntity> findByStateInOrderByCreatedAtAsc(List<String> states);

    List<CustomWfTaskJpaEntity> findByStateInOrderByPriorityDescCreatedAtAsc(List<String> states);
}