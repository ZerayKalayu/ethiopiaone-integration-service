package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(
        name = "public_service_document",
        indexes = {
                @Index(name = "idx_doc_type", columnList = "service_type_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicServiceDocumentJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "service_type_id", nullable = false)
    private UUID serviceTypeId;

    @Column(name = "document_name", nullable = false)
    private String documentName;

    @Column(name = "document_code", nullable = false, length = 100)
    private String documentCode;

    @Column(name = "is_mandatory", nullable = false)
    private boolean mandatory;

    @Column(name = "max_count", nullable = false)
    private int maxCount;
}
