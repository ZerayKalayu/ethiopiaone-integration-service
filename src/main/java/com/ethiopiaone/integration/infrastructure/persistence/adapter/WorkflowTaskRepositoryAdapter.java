package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.WorkflowTaskRepository;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.WorkflowTaskPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.WorkflowTaskJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WorkflowTaskRepositoryAdapter
        implements WorkflowTaskRepository {

    private static final List<WorkflowTaskState> OPEN_STATES =
            List.of(WorkflowTaskState.CREATED, WorkflowTaskState.ASSIGNED);

    private final WorkflowTaskJpaRepository jpaRepository;
    private final WorkflowTaskPersistenceMapper mapper;

    @Override
    public WorkflowTask save(WorkflowTask task) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(task)));
    }

    @Override
    public Optional<WorkflowTask> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<WorkflowTask> findByUserTaskKey(Long userTaskKey) {
        return jpaRepository.findByUserTaskKey(userTaskKey).map(mapper::toDomain);
    }

    @Override
    public Optional<WorkflowTask> findOpenByProcessInstanceAndElement(
            Long processInstanceKey,
            String elementId
    ) {
        return jpaRepository
                .findFirstByProcessInstanceKeyAndElementIdAndStateIn(
                        processInstanceKey,
                        elementId,
                        OPEN_STATES
                )
                .map(mapper::toDomain);
    }

    @Override
    public List<WorkflowTask> findByBusinessKey(String businessKey) {
        return jpaRepository.findByBusinessKeyOrderByCreatedAtAsc(businessKey)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WorkflowTask> findOpenByBusinessKey(String businessKey) {
        return jpaRepository
                .findByBusinessKeyAndStateInOrderByCreatedAtAsc(
                        businessKey,
                        OPEN_STATES
                )
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WorkflowTask> findOpenByProcessInstanceKey(Long processInstanceKey) {
        return jpaRepository
                .findByProcessInstanceKeyAndStateInOrderByCreatedAtAsc(
                        processInstanceKey,
                        OPEN_STATES
                )
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WorkflowTask> findAllOpen() {
        return jpaRepository.findByStateInOrderByCreatedAtAsc(OPEN_STATES)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WorkflowTask> findOpenByAssignee(String assignee) {
        return jpaRepository.findByStateInAndAssigneeOrderByCreatedAtAsc(
                        OPEN_STATES, assignee)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WorkflowTask> findOpenUnassigned() {
        return jpaRepository.findByStateInAndAssigneeIsNullOrderByCreatedAtAsc(
                        OPEN_STATES)
                .stream().map(mapper::toDomain).toList();
    }
}
