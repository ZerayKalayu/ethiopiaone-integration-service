package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfTokenJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomWfTokenJpaRepository
        extends JpaRepository<CustomWfTokenJpaEntity, Long> {

    List<CustomWfTokenJpaEntity> findByInstanceKeyOrderByIdAsc(String instanceKey);

    List<CustomWfTokenJpaEntity> findByInstanceKeyAndStateOrderByIdAsc(String instanceKey, String state);
}