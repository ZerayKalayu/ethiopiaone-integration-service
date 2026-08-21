package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "user_workflow_roles",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_user_workflow_roles",
                        columnNames = {"username", "workflow_role"}
                )
        },
        indexes = {
                @Index(name = "idx_user_workflow_roles_username",
                        columnList = "username"),
                @Index(name = "idx_user_workflow_roles_role",
                        columnList = "workflow_role")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserWorkflowRoleJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @Column(name = "workflow_role", nullable = false, length = 50)
    private String workflowRole;

    @Column(name = "display_name", length = 200)
    private String displayName;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
