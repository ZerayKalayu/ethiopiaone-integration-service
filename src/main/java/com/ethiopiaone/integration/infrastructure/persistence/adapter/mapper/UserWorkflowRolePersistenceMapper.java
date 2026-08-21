package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import com.ethiopiaone.integration.infrastructure.persistence.entity.UserWorkflowRoleJpaEntity;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class UserWorkflowRolePersistenceMapper {

    public UserWorkflowRoleJpaEntity toEntity(UserWorkflowRole domain) {
        return UserWorkflowRoleJpaEntity.builder()
                .id(domain.getId() != null ? domain.getId() : UUID.randomUUID())
                .username(domain.getUsername())
                .workflowRole(domain.getWorkflowRole())
                .displayName(domain.getDisplayName())
                .email(domain.getEmail())
                .passwordHash(domain.getPasswordHash())
                .active(domain.isActive())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }

    public UserWorkflowRole toDomain(UserWorkflowRoleJpaEntity entity) {
        return UserWorkflowRole.builder()
                .id(entity.getId())
                .username(entity.getUsername())
                .workflowRole(entity.getWorkflowRole())
                .displayName(entity.getDisplayName())
                .email(entity.getEmail())
                .passwordHash(entity.getPasswordHash())
                .active(entity.isActive())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
