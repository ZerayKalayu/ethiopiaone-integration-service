package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "custom_wf_task",
        indexes = @Index(name = "idx_custom_wf_task_instance", columnList = "instance_key, state")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomWfTaskJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "instance_key", nullable = false, length = 64)
    private String instanceKey;

    @Column(name = "token_id", nullable = false)
    private Long tokenId;

    @Column(name = "element_id", nullable = false, length = 255)
    private String elementId;

    @Column(name = "task_name", length = 255)
    private String taskName;

    @Column(name = "candidate_groups", length = 255)
    private String candidateGroups;

    /**
     * {@code <ethio:formDefinition formId="..."/>} as parsed from the deployed BPMN,
     * snapshotted onto the task at creation so a running instance keeps the binding
     * its definition version had (a later deployment of the same key would otherwise
     * change the form an in-flight task is supposed to show).
     */
    @Column(name = "form_id", length = 255)
    private String formId;

    /**
     * {@code <ethio:formDefinition formKey="..."/>} (V45), snapshotted beside
     * {@code form_id} for the same reason. Resolved at read time through
     * {@code GET /api/v1/forms/by-key/{key}}, which only returns PUBLISHED rows.
     */
    @Column(name = "form_key", length = 255)
    private String formKey;

    @Column(name = "assignee", length = 255)
    private String assignee;

    @Column(name = "state", nullable = false, length = 20)
    private String state;

    @Column(name = "priority", nullable = false)
    private Integer priority;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}