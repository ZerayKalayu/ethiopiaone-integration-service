package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "public_service",
        indexes = {
                @Index(name = "idx_service_category", columnList = "category_id"),
                @Index(name = "idx_service_status", columnList = "status"),
                @Index(name = "idx_service_bpmn", columnList = "bpmn_process_id"),
                @Index(name = "idx_service_org", columnList = "org_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicServiceJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "org_id", nullable = false)
    private UUID orgId;

    @Column(name = "code", nullable = false, unique = true, length = 100)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "bpmn_process_id", length = 255)
    private String bpmnProcessId;

    @Column(name = "default_cost", precision = 10, scale = 2)
    private BigDecimal defaultCost;

    @Column(name = "default_processing_days")
    private Integer defaultProcessingDays;

    @Column(name = "requires_documents", nullable = false)
    private boolean requiresDocuments;

    @Column(name = "is_online", nullable = false)
    private boolean online;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
