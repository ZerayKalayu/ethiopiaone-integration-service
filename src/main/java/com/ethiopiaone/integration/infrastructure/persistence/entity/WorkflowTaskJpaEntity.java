package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "workflow_task",
        indexes = {
                @Index(name = "idx_workflow_task_business_key",
                        columnList = "business_key, state"),
                @Index(name = "idx_workflow_task_element",
                        columnList = "business_key, element_id"),
                @Index(name = "idx_workflow_task_process_instance",
                        columnList = "process_instance_key")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowTaskJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_task_key", nullable = false)
    private Long userTaskKey;

    @Column(name = "process_instance_key", nullable = false)
    private Long processInstanceKey;

    @Column(name = "element_id", nullable = false, length = 255)
    private String elementId;

    @Column(name = "task_name", length = 255)
    private String taskName;

    @Column(name = "business_key", nullable = false, length = 255)
    private String businessKey;

    @Column(name = "assignee", length = 255)
    private String assignee;

    @Column(name = "required_role", length = 50)
    private String requiredRole;

    @Column(name = "candidate_groups", length = 255)
    private String candidateGroups;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 30)
    private WorkflowTaskState state;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
