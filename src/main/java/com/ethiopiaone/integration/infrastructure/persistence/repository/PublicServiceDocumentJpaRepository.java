package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceDocumentJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PublicServiceDocumentJpaRepository
        extends JpaRepository<PublicServiceDocumentJpaEntity, UUID> {

    List<PublicServiceDocumentJpaEntity> findByServiceTypeIdOrderByDocumentNameAsc(UUID serviceTypeId);
}
