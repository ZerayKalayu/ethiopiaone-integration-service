package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskHistoryRepository;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTaskHistory;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfTaskHistoryJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfTaskHistoryJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CustomWfTaskHistoryAdapter
        implements CustomWfTaskHistoryRepository {

    private final CustomWfTaskHistoryJpaRepository repo;

    @Override
    public CustomWfTaskHistory save(CustomWfTaskHistory history) {
        return toDomain(repo.save(toEntity(history)));
    }

    @Override
    public Optional<CustomWfTaskHistory> findById(UUID id) {
        return repo.findById(id).map(CustomWfTaskHistoryAdapter::toDomain);
    }

    @Override
    public List<CustomWfTaskHistory> findByTaskId(Long taskId) {
        return repo.findByTaskId(taskId).stream().map(CustomWfTaskHistoryAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfTaskHistory> findByInstanceKey(String instanceKey) {
        return repo.findByInstanceKey(instanceKey).stream().map(CustomWfTaskHistoryAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfTaskHistory> findByBusinessKey(String businessKey) {
        return repo.findByBusinessKey(businessKey).stream().map(CustomWfTaskHistoryAdapter::toDomain).toList();
    }

    static CustomWfTaskHistoryJpaEntity toEntity(CustomWfTaskHistory h) {
        return CustomWfTaskHistoryJpaEntity.builder()
                .id(h.id())
                .taskId(h.taskId())
                .instanceKey(h.instanceKey())
                .elementId(h.elementId())
                .taskName(h.taskName())
                .businessKey(h.businessKey())
                .formKey(h.formKey())
                .completedBy(h.completedBy())
                .completedAt(h.completedAt())
                .variables(h.variables() == null ? Map.of() : h.variables())
                .recordedAt(h.recordedAt())
                .build();
    }

    static CustomWfTaskHistory toDomain(CustomWfTaskHistoryJpaEntity e) {
        return new CustomWfTaskHistory(
                e.getId(), e.getTaskId(), e.getInstanceKey(), e.getElementId(), e.getTaskName(),
                e.getBusinessKey(), e.getFormKey(), e.getCompletedBy(), e.getCompletedAt(),
                e.getVariables() == null ? Map.of() : e.getVariables(), e.getRecordedAt());
    }
}
