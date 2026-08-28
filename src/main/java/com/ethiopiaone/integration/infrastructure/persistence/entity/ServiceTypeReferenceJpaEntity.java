package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "service_type_reference",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_service_type_reference",
                        columnNames = {"service_category", "service_type"}
                )
        },
        indexes = {
                @Index(name = "idx_service_type_reference_category",
                        columnList = "service_category")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceTypeReferenceJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "service_category", nullable = false, length = 100)
    private String serviceCategory;

    @Column(name = "service_type", nullable = false, length = 100)
    private String serviceType;

    @Column(name = "label", length = 255)
    private String label;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}
