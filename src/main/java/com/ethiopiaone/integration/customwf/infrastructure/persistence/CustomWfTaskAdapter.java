package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfTaskJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfTaskJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CustomWfTaskAdapter
        implements com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository {

    private final CustomWfTaskJpaRepository repo;

    @Override
    public CustomWfTask save(CustomWfTask t) {
        return toDomain(repo.save(toEntity(t)));
    }

    @Override
    public Optional<CustomWfTask> findById(Long id) {
        return repo.findById(id).map(CustomWfTaskAdapter::toDomain);
    }

    @Override
    public Optional<CustomWfTask> findByIdAndState(Long id, CustomWfTaskState state) {
        return repo.findById(id).filter(t -> t.getState().equals(state.name())).map(CustomWfTaskAdapter::toDomain);
    }

    @Override
    public List<CustomWfTask> findByInstanceKeyAndState(Long instanceId, CustomWfTaskState state) {
        return repo.findByInstanceKeyAndStateOrderByCreatedAtAsc(String.valueOf(instanceId), state.name())
                .stream().map(CustomWfTaskAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfTask> findByState(CustomWfTaskState state) {
        return repo.findByStateOrderByCreatedAtAsc(state.name()).stream().map(CustomWfTaskAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfTask> findByInstanceKey(Long instanceId) {
        return repo.findByInstanceKeyOrderByCreatedAtAsc(String.valueOf(instanceId))
                .stream().map(CustomWfTaskAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfTask> findOpen() {
        return repo.findByStateInOrderByPriorityDescCreatedAtAsc(List.of("CREATED", "ASSIGNED"))
                .stream().map(CustomWfTaskAdapter::toDomain).toList();
    }

    static CustomWfTaskJpaEntity toEntity(CustomWfTask t) {
        return CustomWfTaskJpaEntity.builder()
                .id(t.id())
                .instanceKey(String.valueOf(t.instanceId()))
                .tokenId(t.tokenId())
                .elementId(t.elementId())
                .taskName(t.taskName())
                .candidateGroups(t.candidateGroups())
                .formId(t.formId())
                .formKey(t.formKey())
                .assignee(t.assignee())
                .state(t.state().name())
                .priority(t.priority())
                .createdAt(t.createdAt())
                .claimedAt(t.claimedAt())
                .completedAt(t.completedAt())
                .build();
    }

    static CustomWfTask toDomain(CustomWfTaskJpaEntity e) {
        return new CustomWfTask(e.getId(), Long.parseLong(e.getInstanceKey()),
                e.getTokenId(), e.getElementId(), e.getTaskName(), e.getCandidateGroups(), e.getFormId(),
                e.getFormKey(),
                e.getAssignee(), CustomWfTaskState.valueOf(e.getState()),
                e.getPriority() == null ? CustomWfTask.DEFAULT_PRIORITY : e.getPriority(),
                e.getCreatedAt(), e.getClaimedAt(), e.getCompletedAt());
    }
}