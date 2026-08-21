package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.WorkflowInstanceStatus;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(
        name = "workflow_instance",
        indexes = {
                @Index(name = "idx_workflow_instance_business_key",
                        columnList = "business_key"),
                @Index(name = "idx_workflow_instance_citizen_app",
                        columnList = "citizen_application_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowInstanceJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "process_instance_key", nullable = false)
    private Long processInstanceKey;

    @Column(name = "bpmn_process_id", nullable = false, length = 255)
    private String bpmnProcessId;

    @Column(name = "process_definition_key", nullable = false)
    private Long processDefinitionKey;

    @Column(name = "business_key", nullable = false, length = 255)
    private String businessKey;

    @Column(name = "correlation_id")
    private UUID correlationId;

    @Column(name = "citizen_application_id")
    private UUID citizenApplicationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private WorkflowInstanceStatus status;

    @Type(JsonType.class)
    @Column(name = "variables", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> variables;

    @CreationTimestamp
    @Column(name = "started_at", updatable = false, nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;
}
