package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.infrastructure.persistence.entity.WorkflowTaskJpaEntity;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Component
public class WorkflowTaskPersistenceMapper {

    public WorkflowTaskJpaEntity toEntity(WorkflowTask domain) {
        return WorkflowTaskJpaEntity.builder()
                .id(domain.getId() != null ? domain.getId() : UUID.randomUUID())
                .userTaskKey(domain.getUserTaskKey())
                .processInstanceKey(domain.getProcessInstanceKey())
                .elementId(domain.getElementId())
                .taskName(domain.getTaskName())
                .businessKey(domain.getBusinessKey())
                .assignee(domain.getAssignee())
                .requiredRole(domain.getRequiredRole())
                .candidateGroups(joinGroups(domain.getCandidateGroups()))
                .state(domain.getState())
                .createdAt(domain.getCreatedAt())
                .claimedAt(domain.getClaimedAt())
                .completedAt(domain.getCompletedAt())
                .build();
    }

    public WorkflowTask toDomain(WorkflowTaskJpaEntity entity) {
        return WorkflowTask.builder()
                .id(entity.getId())
                .userTaskKey(entity.getUserTaskKey())
                .processInstanceKey(entity.getProcessInstanceKey())
                .elementId(entity.getElementId())
                .taskName(entity.getTaskName())
                .businessKey(entity.getBusinessKey())
                .assignee(entity.getAssignee())
                .requiredRole(entity.getRequiredRole())
                .candidateGroups(splitGroups(entity.getCandidateGroups()))
                .state(entity.getState())
                .createdAt(entity.getCreatedAt())
                .claimedAt(entity.getClaimedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private String joinGroups(List<String> groups) {
        if (groups == null || groups.isEmpty()) {
            return null;
        }
        return String.join(",", groups);
    }

    private List<String> splitGroups(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
