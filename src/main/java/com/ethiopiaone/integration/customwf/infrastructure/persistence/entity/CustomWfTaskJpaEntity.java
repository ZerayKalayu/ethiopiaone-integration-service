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