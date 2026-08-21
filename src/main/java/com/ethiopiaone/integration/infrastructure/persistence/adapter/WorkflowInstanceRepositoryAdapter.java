package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.domain.model.WorkflowInstance;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.WorkflowInstancePersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.WorkflowInstanceJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WorkflowInstanceRepositoryAdapter
        implements WorkflowInstanceRepository {

    private final WorkflowInstanceJpaRepository jpaRepository;
    private final WorkflowInstancePersistenceMapper mapper;

    @Override
    public WorkflowInstance save(WorkflowInstance instance) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(instance)));
    }

    @Override
    public Optional<WorkflowInstance> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<WorkflowInstance> findByProcessInstanceKey(Long processInstanceKey) {
        return jpaRepository.findByProcessInstanceKey(processInstanceKey).map(mapper::toDomain);
    }

    @Override
    public Optional<WorkflowInstance> findByCitizenApplicationId(UUID citizenApplicationId) {
        return jpaRepository.findByCitizenApplicationId(citizenApplicationId).map(mapper::toDomain);
    }

    @Override
    public Optional<WorkflowInstance> findByBusinessKey(String businessKey) {
        return jpaRepository.findByBusinessKey(businessKey).map(mapper::toDomain);
    }

    @Override
    public List<WorkflowInstance> findAll() {
        return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
    }
}
