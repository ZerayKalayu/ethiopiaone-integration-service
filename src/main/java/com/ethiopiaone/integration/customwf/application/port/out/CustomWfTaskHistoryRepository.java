package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfTaskHistory;

import java.util.List;
import java.util.UUID;

/**
 * Persistence port for custom-engine user-task completion history.
 */
public interface CustomWfTaskHistoryRepository {

    CustomWfTaskHistory save(CustomWfTaskHistory history);

    List<CustomWfTaskHistory> findByTaskId(Long taskId);

    List<CustomWfTaskHistory> findByInstanceKey(String instanceKey);

    List<CustomWfTaskHistory> findByBusinessKey(String businessKey);
}
