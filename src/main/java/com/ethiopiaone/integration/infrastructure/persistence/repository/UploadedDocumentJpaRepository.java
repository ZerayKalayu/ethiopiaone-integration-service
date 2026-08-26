// infrastructure/persistence/repository/UploadedDocumentJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.UploadedDocumentJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UploadedDocumentJpaRepository
        extends JpaRepository<UploadedDocumentJpaEntity, UUID> {

    List<UploadedDocumentJpaEntity> findByApplicationId(UUID applicationId);
}
