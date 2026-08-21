package com.ethiopiaone.integration.domain.model;

import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A workflow role assignment for a user. One row per user-role pair,
 * replacing the YAML user-workflow-roles config.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserWorkflowRole {

    private UUID id;
    private String username;
    private String workflowRole;
    private String displayName;
    private String email;
    private String passwordHash;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
