// infrastructure/persistence/entity/ServiceRequestJpaEntity.java
package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(
        name = "service_requests",
        indexes = {
                @Index(name = "idx_request_citizen",     columnList = "citizen_profile_id"),
                @Index(name = "idx_request_status",      columnList = "applicationStatus"),
                @Index(name = "idx_request_service",     columnList = "service_id"),
                @Index(name = "idx_request_ref_number",  columnList = "reference_number")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceRequestJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "citizen_profile_id", nullable = false)
    private UUID citizenProfileId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "service_integration_id", nullable = false)
    private UUID serviceIntegrationId;

    @Column(name = "reference_number", nullable = false, unique = true, updatable = false)
    private String referenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RequestStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "submission_payload", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> submissionPayload;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "agency_response", columnDefinition = "jsonb")
    private Map<String, Object> agencyResponse;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @CreationTimestamp
    @Column(name = "submitted_at", updatable = false, nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "estimated_completion_date")
    private LocalDateTime estimatedCompletionDate;
}