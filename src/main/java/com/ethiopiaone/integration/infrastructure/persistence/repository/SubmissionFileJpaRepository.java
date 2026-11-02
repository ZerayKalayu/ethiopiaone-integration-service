// infrastructure/persistence/repository/SubmissionFileJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.SubmissionFileJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SubmissionFileJpaRepository extends JpaRepository<SubmissionFileJpaEntity, UUID> {

    List<SubmissionFileJpaEntity> findBySubmissionIdOrderByCreatedAtAsc(UUID submissionId);

    List<SubmissionFileJpaEntity> findBySubmissionIdAndFieldKeyOrderByCreatedAtAsc(
            UUID submissionId, String fieldKey);
}
