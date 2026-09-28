package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfDefinitionJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfDefinitionJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CustomWfDefinitionAdapter
        implements com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository {

    private final CustomWfDefinitionJpaRepository repo;

    @Override
    public CustomWfDefinition save(CustomWfDefinition d) {
        CustomWfDefinitionJpaEntity e = repo.save(toEntity(d));
        return toDomain(e);
    }

    @Override
    public Optional<CustomWfDefinition> findById(Long id) {
        return repo.findById(id).map(CustomWfDefinitionAdapter::toDomain);
    }

    @Override
    public List<CustomWfDefinition> findByDefinitionKey(String definitionKey) {
        return repo.findByDefinitionKeyOrderByVersionDesc(definitionKey).stream().map(CustomWfDefinitionAdapter::toDomain).toList();
    }

    @Override
    public Optional<CustomWfDefinition> findLatestActive(String definitionKey) {
        return repo.findFirstByDefinitionKeyAndActiveTrueOrderByVersionDesc(definitionKey).map(CustomWfDefinitionAdapter::toDomain);
    }

    @Override
    public List<CustomWfDefinition> findAllDefinitions() {
        return repo.findAll().stream().map(CustomWfDefinitionAdapter::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        repo.deleteById(id);
    }

    static CustomWfDefinitionJpaEntity toEntity(CustomWfDefinition d) {
        return CustomWfDefinitionJpaEntity.builder()
                .id(d.id())
                .definitionKey(d.definitionKey())
                .name(d.name())
                .version(d.version())
                .bpmnXml(d.bpmnXml())
                .active(d.active())
                .deployedAt(d.deployedAt() != null ? d.deployedAt() : java.time.LocalDateTime.now())
                .build();
    }

    static CustomWfDefinition toDomain(CustomWfDefinitionJpaEntity e) {
        return new CustomWfDefinition(e.getId(), e.getDefinitionKey(), e.getName(),
                e.getVersion(), e.getBpmnXml(), Boolean.TRUE.equals(e.getActive()),
                e.getDeployedAt(), null);
    }
}