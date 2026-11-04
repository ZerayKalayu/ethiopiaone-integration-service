package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ApplicationCommentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApplicationCommentJpaRepository extends JpaRepository<ApplicationCommentEntity, UUID> {
    List<ApplicationCommentEntity> findByApplicationIdOrderByCreatedAtAsc(UUID applicationId);
    List<ApplicationCommentEntity> findByApplicationIdAndVisibilityOrderByCreatedAtAsc(UUID applicationId, com.ethiopiaone.integration.domain.model.ApplicationComment.Visibility visibility);
}
