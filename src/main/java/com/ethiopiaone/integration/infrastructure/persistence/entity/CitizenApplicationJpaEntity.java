// infrastructure/persistence/entity/CitizenApplicationJpaEntity.java
package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(
        name = "citizen_applications",
        indexes = {
                @Index(name = "idx_citizen_app_number",
                        columnList = "application_number"),
                @Index(name = "idx_citizen_app_service_id",
                        columnList = "service_id"),
                @Index(name = "idx_citizen_app_email",
                        columnList = "email"),
                @Index(name = "idx_citizen_app_phone",
                        columnList = "phone_number"),
                @Index(name = "idx_citizen_app_status",
                        columnList = "application_status"),
                @Index(name = "idx_citizen_app_submitted_by",
                        columnList = "submitted_by")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CitizenApplicationJpaEntity {

    // Hibernate plumbing only — NEVER exposed in domain model or API
    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    // ── Service identification ─────────────────────────────────────────────
    @Column(name = "service_id", nullable = false)
    private UUID serviceId;
    @Column(name = "application_id")   // ← ADD THIS column
    private UUID applicationId;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(name = "service_category", nullable = false)
    private String serviceCategory;

    @Column(name = "service_type", length = 100)
    private String serviceType;

    @Column(name = "submitted_by", length = 100)
    private String submittedBy;

    // ── Applicant core — real typed columns for direct querying ────────────
    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "region", nullable = false)
    private String region;

    // ── Extended applicant identity — JSONB (GIN indexed) ─────────────────
    // Contains: fatherName, grandfatherName, dateOfBirth, gender,
    //           nationality, zone, woreda, kebele, houseNumber
    @Type(JsonType.class)
    @Column(name = "applicant_info", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> applicantInfo;

    // ── Service-specific form data — JSONB ─────────────────────────────────
    @Type(JsonType.class)
    @Column(name = "service_form_data", columnDefinition = "jsonb",
            nullable = false)
    private Map<String, Object> serviceFormData;

    // ── Document references — JSONB array ─────────────────────────────────
    @Type(JsonType.class)
    @Column(name = "uploaded_documents", columnDefinition = "jsonb",
            nullable = false)
    private List<Map<String, Object>> uploadedDocuments;

    // ── Application lifecycle ──────────────────────────────────────────────
    @Column(name = "application_number", nullable = false, unique = true,
            updatable = false)
    private String applicationNumber;

    // Plain VARCHAR — NOT a custom PG enum type.
    // @Enumerated(EnumType.STRING) with no columnDefinition override.
    // Avoids the PostgreSQL custom-enum casting bug.
    @Enumerated(EnumType.STRING)
    @Column(name = "application_status", nullable = false, length = 20)
    private ApplicationStatus applicationStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_workflow_step", nullable = false, length = 50)
    private WorkflowStep currentWorkflowStep;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_workflow_outcome", nullable = false, length = 50)
    private WorkflowOutcome currentWorkflowOutcome;


// ─────────────────────────────────────────────────────────────
// Current work assignment
// ─────────────────────────────────────────────────────────────

    @Column(name = "assigned_agency", length = 100)
    private String assignedAgency;

    @Column(name = "assigned_role", length = 100)
    private String assignedRole;

    @Column(name = "assigned_officer", length = 100)
    private String assignedOfficer;

    @Column(name="review_comment", length = 250)
    private String reviewComment;

    // ── Correction / information requested tracking ────────────────────────
    @Column(name = "correction_requested_by", length = 255)
    private String correctionRequestedBy;

    @Column(name = "correction_requested_at")
    private LocalDateTime correctionRequestedAt;

    @Column(name = "correction_message", columnDefinition = "TEXT")
    private String correctionMessage;

    @Column(name = "correction_count")
    private Integer correctionCount;

    @CreationTimestamp
    @Column(name = "submitted_at", updatable = false, nullable = false)
    private LocalDateTime submittedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // ── Camunda workflow correlation ───────────────────────────────────────
    @Column(name = "workflow_definition_id")
    private UUID workflowDefinitionId;

    @Column(name = "workflow_instance_id")
    private UUID workflowInstanceId;

    @Column(name = "current_workflow_task_id")
    private UUID currentWorkflowTaskId;

    @Column(name = "process_definition_key")
    private Long processDefinitionKey;

    @Column(name = "process_instance_key")
    private Long processInstanceKey;

    @Column(name = "current_user_task_key")
    private Long currentUserTaskKey;

    @Column(name = "bpmn_process_id", length = 255)
    private String bpmnProcessId;

    // ── Engine selection (CAMUNDA or CUSTOM) ───────────────────────────────
    @Column(name = "engine_type", length = 20)
    private String engineType;

    @Column(name = "custom_instance_key", length = 64)
    private String customInstanceKey;

    // ── Form version pin (V102) ─────────────────────────────────────────────
    // The exact form_definition row the citizen filled in, so review keeps
    // showing that version after a newer one is published.
    @Column(name = "form_definition_id")
    private Long formDefinitionId;

    @Column(name = "form_version")
    private Integer formVersion;
}