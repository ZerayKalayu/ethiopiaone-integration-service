package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * {@code wf_task_role_override} (V40). One row per role per element, so a task
 * claimable by several groups keeps one row per group. There is deliberately no
 * FK on {@code role} — the roles table is a user-to-role assignment table, not
 * a role registry.
 */
@Entity
@Table(name = "wf_task_role_override")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WfTaskRoleOverrideJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "package_id", nullable = false)
    private Long packageId;

    @Column(name = "element_id", nullable = false, length = 255)
    private String elementId;

    @Column(name = "role", nullable = false, length = 100)
    private String role;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
