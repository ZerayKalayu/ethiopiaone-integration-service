package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicServiceJpaRepository extends JpaRepository<PublicServiceJpaEntity, UUID> {

    List<PublicServiceJpaEntity> findByCategoryIdOrderByNameAsc(UUID categoryId);

    List<PublicServiceJpaEntity> findByCategoryIdAndStatusOrderByNameAsc(UUID categoryId, String status);

    Optional<PublicServiceJpaEntity> findByBpmnProcessId(String bpmnProcessId);

    boolean existsByCode(String code);
}
