package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.TaskNote;

import java.util.List;
import java.util.UUID;

public interface TaskNoteRepository {

    TaskNote save(TaskNote note);

    List<TaskNote> findByApplicationId(UUID applicationId);

    List<TaskNote> findByApplicationIdOrderByCreatedAt(UUID applicationId);
}
