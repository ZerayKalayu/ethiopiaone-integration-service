package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "workflow_definition",
        indexes = {
                @Index(name = "idx_workflow_definition_bpmn_process_id",
                        columnList = "bpmn_process_id, version")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowDefinitionJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "bpmn_process_id", nullable = false, length = 255)
    private String bpmnProcessId;

    @Column(name = "process_definition_key", nullable = false)
    private Long processDefinitionKey;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "resource_name", length = 255)
    private String resourceName;

    @CreationTimestamp
    @Column(name = "deployed_at", updatable = false, nullable = false)
    private LocalDateTime deployedAt;
}
