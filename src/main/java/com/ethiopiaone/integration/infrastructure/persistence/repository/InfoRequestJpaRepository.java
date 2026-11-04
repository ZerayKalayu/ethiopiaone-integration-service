package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.InfoRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InfoRequestJpaRepository extends JpaRepository<InfoRequestEntity, UUID> {
    List<InfoRequestEntity> findByApplicationIdOrderByCreatedAtDesc(UUID applicationId);
}
