package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.TaskNoteRepository;
import com.ethiopiaone.integration.domain.model.TaskNote;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.TaskNotePersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.TaskNoteJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TaskNoteRepositoryAdapter implements TaskNoteRepository {

    private final TaskNoteJpaRepository jpaRepository;
    private final TaskNotePersistenceMapper mapper;

    @Override
    public TaskNote save(TaskNote note) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(note)));
    }

    @Override
    public List<TaskNote> findByApplicationId(UUID applicationId) {
        return jpaRepository.findByApplicationIdOrderByCreatedAtAsc(applicationId)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<TaskNote> findByApplicationIdOrderByCreatedAt(UUID applicationId) {
        return findByApplicationId(applicationId);
    }
}
