// infrastructure/persistence/adapter/UploadedDocumentRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.UploadedDocumentRepository;
import com.ethiopiaone.integration.domain.model.UploadedDocument;
import com.ethiopiaone.integration.infrastructure.persistence.entity.UploadedDocumentJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.UploadedDocumentJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class UploadedDocumentRepositoryAdapter implements UploadedDocumentRepository {

    private final UploadedDocumentJpaRepository jpa;

    @Override
    public UploadedDocument save(UploadedDocument document) {
        UploadedDocumentJpaEntity entity = toJpa(document);
        UploadedDocumentJpaEntity saved = jpa.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<UploadedDocument> findById(UUID id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<UploadedDocument> findByApplicationId(UUID applicationId) {
        return jpa.findByApplicationId(applicationId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpa.deleteById(id);
    }

    // ── Mapping ────────────────────────────────────────────────────────────────

    private UploadedDocumentJpaEntity toJpa(UploadedDocument domain) {
        return UploadedDocumentJpaEntity.builder()
                .id(domain.id())
                .applicationId(domain.applicationId())
                .originalFilename(domain.originalFilename())
                .contentType(domain.contentType())
                .size(domain.size())
                .bucketName(domain.bucketName())
                .objectName(domain.objectName())
                .storageUrl(domain.storageUrl())
                .uploadedAt(domain.uploadedAt())
                .build();
    }

    private UploadedDocument toDomain(UploadedDocumentJpaEntity entity) {
        return new UploadedDocument(
                entity.getId(),
                entity.getApplicationId(),
                entity.getOriginalFilename(),
                entity.getContentType(),
                entity.getSize(),
                entity.getBucketName(),
                entity.getObjectName(),
                entity.getStorageUrl(),
                entity.getUploadedAt()
        );
    }
}
