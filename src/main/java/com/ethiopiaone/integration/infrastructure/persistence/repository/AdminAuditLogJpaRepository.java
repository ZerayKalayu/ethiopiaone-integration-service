package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.AdminAuditLogJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminAuditLogJpaRepository
        extends JpaRepository<AdminAuditLogJpaEntity, Long> {

    List<AdminAuditLogJpaEntity> findTop20ByOrderByCreatedAtDesc();
}
