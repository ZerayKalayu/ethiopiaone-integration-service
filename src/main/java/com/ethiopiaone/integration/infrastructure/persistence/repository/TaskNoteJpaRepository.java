package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.TaskNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskNoteJpaRepository extends JpaRepository<TaskNoteEntity, UUID> {

    List<TaskNoteEntity> findByApplicationIdOrderByCreatedAtAsc(UUID applicationId);
}
