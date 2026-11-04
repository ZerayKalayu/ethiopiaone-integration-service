package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskHistoryRepository;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTaskHistory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomWfTaskHistoryService {

    private final CustomWfTaskHistoryRepository historyRepository;

    /**
     * Records a task completion in the audit history: who completed it, when,
     * and which values were submitted. Runs in the caller's transaction so the
     * engine completion and the history record stay atomic.
     */
    @Transactional
    public CustomWfTaskHistory recordCompletion(
            CustomWfTask task,
            String businessKey,
            String completedBy,
            Map<String, Object> variables
    ) {
        CustomWfTaskHistory history = new CustomWfTaskHistory(
                UUID.randomUUID(),
                task.id(),
                String.valueOf(task.instanceId()),
                task.elementId(),
                task.taskName(),
                businessKey,
                task.formKey(),
                completedBy,
                task.completedAt(),
                variables == null ? Map.of() : variables,
                LocalDateTime.now()
        );
        CustomWfTaskHistory saved = historyRepository.save(history);
        log.info("Recorded task history for task {} completed by {} at {}",
                task.id(), completedBy, task.completedAt());
        return saved;
    }
}
