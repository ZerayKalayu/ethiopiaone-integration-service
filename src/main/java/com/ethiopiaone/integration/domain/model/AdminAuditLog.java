package com.ethiopiaone.integration.domain.model;

import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit record of an admin action against the process/binding
 * management surface (deploy, activate, retire, bind, lifecycle change).
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAuditLog {

    private Long id;
    private String actor;
    private String action;
    private String targetType;
    private String targetId;
    private String detail;
    private LocalDateTime createdAt;
}
