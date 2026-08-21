package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.infrastructure.persistence.entity.WorkflowTaskJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkflowTaskJpaRepository
        extends JpaRepository<WorkflowTaskJpaEntity, UUID> {

    Optional<WorkflowTaskJpaEntity> findByUserTaskKey(Long userTaskKey);

    Optional<WorkflowTaskJpaEntity> findFirstByProcessInstanceKeyAndElementIdAndState(
            Long processInstanceKey,
            String elementId,
            WorkflowTaskState state
    );

    List<WorkflowTaskJpaEntity> findByBusinessKeyOrderByCreatedAtAsc(String businessKey);

    List<WorkflowTaskJpaEntity> findByBusinessKeyAndStateOrderByCreatedAtAsc(
            String businessKey,
            WorkflowTaskState state
    );

    List<WorkflowTaskJpaEntity> findByBusinessKeyAndStateInOrderByCreatedAtAsc(
            String businessKey,
            Iterable<WorkflowTaskState> states
    );

    List<WorkflowTaskJpaEntity> findByProcessInstanceKeyAndStateOrderByCreatedAtAsc(
            Long processInstanceKey,
            WorkflowTaskState state
    );

    List<WorkflowTaskJpaEntity> findByProcessInstanceKeyAndStateInOrderByCreatedAtAsc(
            Long processInstanceKey,
            Iterable<WorkflowTaskState> states
    );

    List<WorkflowTaskJpaEntity> findByStateOrderByCreatedAtAsc(WorkflowTaskState state);

    List<WorkflowTaskJpaEntity> findByStateInOrderByCreatedAtAsc(Iterable<WorkflowTaskState> states);

    List<WorkflowTaskJpaEntity> findByStateAndAssigneeOrderByCreatedAtAsc(
            WorkflowTaskState state,
            String assignee
    );

    List<WorkflowTaskJpaEntity> findByStateInAndAssigneeOrderByCreatedAtAsc(
            Iterable<WorkflowTaskState> states,
            String assignee
    );

    List<WorkflowTaskJpaEntity> findByStateAndAssigneeIsNullOrderByCreatedAtAsc(
            WorkflowTaskState state
    );

    List<WorkflowTaskJpaEntity> findByStateInAndAssigneeIsNullOrderByCreatedAtAsc(
            Iterable<WorkflowTaskState> states
    );

    Optional<WorkflowTaskJpaEntity> findFirstByProcessInstanceKeyAndElementIdAndStateIn(
            Long processInstanceKey,
            String elementId,
            Iterable<WorkflowTaskState> states
    );
}
