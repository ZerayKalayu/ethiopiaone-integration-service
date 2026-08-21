package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.WorkflowDefinitionPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.WorkflowDefinitionJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WorkflowDefinitionRepositoryAdapter
        implements WorkflowDefinitionRepository {

    private final WorkflowDefinitionJpaRepository jpaRepository;
    private final WorkflowDefinitionPersistenceMapper mapper;

    @Override
    public WorkflowDefinition save(WorkflowDefinition definition) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(definition)));
    }

    @Override
    public Optional<WorkflowDefinition> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<WorkflowDefinition> findLatestByBpmnProcessId(String bpmnProcessId) {
        return jpaRepository.findTopByBpmnProcessIdOrderByVersionDesc(bpmnProcessId)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<WorkflowDefinition> findByProcessDefinitionKey(Long processDefinitionKey) {
        return jpaRepository.findByProcessDefinitionKey(processDefinitionKey)
                .map(mapper::toDomain);
    }

    @Override
    public List<WorkflowDefinition> findAll() {
        return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
    }
}
