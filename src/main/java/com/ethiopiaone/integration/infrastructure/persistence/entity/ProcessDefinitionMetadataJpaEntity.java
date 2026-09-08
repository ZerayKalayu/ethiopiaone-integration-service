package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "process_definition_metadata",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_process_definition_metadata_element",
                        columnNames = {"process_definition_key", "element_id"}
                )
        },
        indexes = {
                @Index(name = "idx_pdm_bpmn_process_id", columnList = "bpmn_process_id"),
                @Index(name = "idx_pdm_element_id", columnList = "element_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessDefinitionMetadataJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "bpmn_process_id", nullable = false, length = 255)
    private String bpmnProcessId;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "process_definition_key", nullable = false)
    private Long processDefinitionKey;

    @Column(name = "element_id", nullable = false, length = 255)
    private String elementId;

    @Column(name = "task_name", length = 255)
    private String taskName;

    @Column(name = "candidate_groups", length = 1024)
    private String candidateGroups;

    @Column(name = "form_id", length = 255)
    private String formId;

    @Column(name = "resource_name", length = 512)
    private String resourceName;

    @Column(name = "org_id", length = 100)
    private String orgId;

    @Column(name = "deployment_status", nullable = false, length = 20)
    private String deploymentStatus;

    @CreationTimestamp
    @Column(name = "deployed_at", updatable = false, nullable = false)
    private LocalDateTime deployedAt;
}
