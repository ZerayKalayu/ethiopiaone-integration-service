// infrastructure/persistence/entity/SubmissionFileJpaEntity.java
package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** JPA mapping for the multi-file upload ledger table (V103). */
@Entity
@Table(
        name = "submission_file_multi",
        indexes = {
                @Index(name = "idx_submission_file_multi_sub", columnList = "submission_id"),
                @Index(name = "idx_submission_file_multi_field", columnList = "submission_id, field_key"),
                @Index(name = "idx_submission_file_multi_checksum", columnList = "checksum_sha256")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmissionFileJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "submission_id", nullable = false)
    private UUID submissionId;

    @Column(name = "field_key", nullable = false, length = 200)
    private String fieldKey;

    @Column(name = "original_name", nullable = false, length = 500)
    private String originalName;

    @Column(name = "stored_name", nullable = false, length = 500)
    private String storedName;

    @Column(name = "mime_type", length = 100)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "checksum_sha256", length = 64)
    private String checksumSha256;

    @Column(name = "uploaded_by", length = 100)
    private String uploadedBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}
