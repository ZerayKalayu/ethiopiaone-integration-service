package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for custom-engine user tasks.
 */
public interface CustomWfTaskRepository {

    CustomWfTask save(CustomWfTask task);

    Optional<CustomWfTask> findById(Long id);

    Optional<CustomWfTask> findByIdAndState(Long id, CustomWfTaskState state);

    List<CustomWfTask> findByInstanceKeyAndState(Long instanceKey, CustomWfTaskState state);

    List<CustomWfTask> findByState(CustomWfTaskState state);

    List<CustomWfTask> findByInstanceKey(Long instanceKey);

    List<CustomWfTask> findOpen();
}