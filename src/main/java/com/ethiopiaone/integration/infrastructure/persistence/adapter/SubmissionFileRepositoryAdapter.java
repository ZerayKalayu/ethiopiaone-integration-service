// infrastructure/persistence/adapter/SubmissionFileRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.SubmissionFileRepository;
import com.ethiopiaone.integration.domain.model.SubmissionFile;
import com.ethiopiaone.integration.infrastructure.persistence.entity.SubmissionFileJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.SubmissionFileJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class SubmissionFileRepositoryAdapter implements SubmissionFileRepository {

    private final SubmissionFileJpaRepository jpa;

    @Override
    public List<SubmissionFile> saveAll(List<SubmissionFile> files) {
        List<SubmissionFileJpaEntity> entities = files.stream().map(this::toJpa).toList();
        return jpa.saveAll(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<SubmissionFile> findById(UUID id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<SubmissionFile> findBySubmissionId(UUID submissionId) {
        return jpa.findBySubmissionIdOrderByCreatedAtAsc(submissionId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<SubmissionFile> findBySubmissionIdAndFieldKey(UUID submissionId, String fieldKey) {
        return jpa.findBySubmissionIdAndFieldKeyOrderByCreatedAtAsc(submissionId, fieldKey)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpa.deleteById(id);
    }

    // ── Mapping ───────────────────────────────────────────────────────────────

    private SubmissionFileJpaEntity toJpa(SubmissionFile domain) {
        return SubmissionFileJpaEntity.builder()
                .id(domain.id())
                .submissionId(domain.submissionId())
                .fieldKey(domain.fieldKey())
                .originalName(domain.originalName())
                .storedName(domain.storedName())
                .mimeType(domain.mimeType())
                .sizeBytes(domain.sizeBytes())
                .checksumSha256(domain.checksumSha256())
                .uploadedBy(domain.uploadedBy())
                .createdAt(domain.createdAt())
                .build();
    }

    private SubmissionFile toDomain(SubmissionFileJpaEntity entity) {
        return new SubmissionFile(
                entity.getId(),
                entity.getSubmissionId(),
                entity.getFieldKey(),
                entity.getOriginalName(),
                entity.getStoredName(),
                entity.getMimeType(),
                entity.getSizeBytes(),
                entity.getChecksumSha256(),
                entity.getUploadedBy(),
                entity.getCreatedAt()
        );
    }
}
