package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A user task belonging to a workflow instance. Mirrors the open/assigned
 * user tasks currently tracked by the legacy workflow mirror tables.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowTask {

    private UUID id;
    private Long userTaskKey;
    private Long processInstanceKey;
    private String elementId;
    private String taskName;
    private String businessKey;
    private String assignee;
    private String requiredRole;
    private String formKey;
    private List<String> candidateGroups;
    private WorkflowTaskState state;
    private LocalDateTime createdAt;
    private LocalDateTime claimedAt;
    private LocalDateTime completedAt;
}
