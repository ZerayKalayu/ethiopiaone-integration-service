package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.AdminAuditLogRepository;
import com.ethiopiaone.integration.domain.model.AdminAuditLog;
import com.ethiopiaone.integration.infrastructure.persistence.entity.AdminAuditLogJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.AdminAuditLogJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AdminAuditLogAdapter implements AdminAuditLogRepository {

    private final AdminAuditLogJpaRepository jpaRepository;

    @Override
    public AdminAuditLog save(AdminAuditLog log) {
        AdminAuditLogJpaEntity entity = AdminAuditLogJpaEntity.builder()
                .actor(log.getActor())
                .action(log.getAction())
                .targetType(log.getTargetType())
                .targetId(log.getTargetId())
                .detail(log.getDetail())
                .createdAt(log.getCreatedAt() != null ? log.getCreatedAt() : LocalDateTime.now())
                .build();
        AdminAuditLogJpaEntity saved = jpaRepository.save(entity);
        return AdminAuditLog.builder()
                .id(saved.getId())
                .actor(saved.getActor())
                .action(saved.getAction())
                .targetType(saved.getTargetType())
                .targetId(saved.getTargetId())
                .detail(saved.getDetail())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    public List<AdminAuditLog> findRecent(int limit) {
        return jpaRepository.findTop20ByOrderByCreatedAtDesc().stream()
                .map(e -> AdminAuditLog.builder()
                        .id(e.getId())
                        .actor(e.getActor())
                        .action(e.getAction())
                        .targetType(e.getTargetType())
                        .targetId(e.getTargetId())
                        .detail(e.getDetail())
                        .createdAt(e.getCreatedAt())
                        .build())
                .toList();
    }
}
