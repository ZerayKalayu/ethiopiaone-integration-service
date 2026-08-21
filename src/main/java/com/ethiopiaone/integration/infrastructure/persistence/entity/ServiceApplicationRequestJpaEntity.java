// infrastructure/persistence/entity/ServiceApplicationRequestJpaEntity.java
package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.PaymentStatus;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "service_application_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceApplicationRequestJpaEntity {

    // Hibernate row-identity plumbing only.
    // NEVER exposed in the domain model or any API response.
    @Id
    @Column(name = "internal_id", updatable = false, nullable = false)
    private UUID internalId;

    @Type(JsonType.class)
    @Column(name = "personal_info", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> personalInfo;

    @Type(JsonType.class)
    @Column(name = "service_details", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> serviceDetails;

    @Type(JsonType.class)
    @Column(name = "attached_documents", columnDefinition = "jsonb", nullable = false)
    private List<Map<String, Object>> attachedDocuments;

    @Column(name = "payment_reference", nullable = false)
    private String paymentReference;

    @Column(name = "payment_amount", nullable = false)
    private BigDecimal paymentAmount;

    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate;

    // Plain VARCHAR in Postgres, real enum in Java.
    // No columnDefinition override — avoids the custom-PG-enum casting bug.
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 20)
    private PaymentStatus paymentStatus;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}