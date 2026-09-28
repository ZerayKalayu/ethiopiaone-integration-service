package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDraftRepository;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDraft;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfDraftJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfDraftJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CustomWfDraftAdapter implements CustomWfDraftRepository {

    private final CustomWfDraftJpaRepository repo;

    @Override
    public CustomWfDraft save(CustomWfDraft d) {
        return toDomain(repo.save(toEntity(d)));
    }

    @Override
    public Optional<CustomWfDraft> findById(Long id) {
        return repo.findById(id).map(CustomWfDraftAdapter::toDomain);
    }

    @Override
    public List<CustomWfDraft> findByDefinitionKeyOrderByUpdatedAtDesc(String definitionKey) {
        return repo.findByDefinitionKeyOrderByUpdatedAtDesc(definitionKey).stream().map(CustomWfDraftAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfDraft> findAll() {
        return repo.findAll().stream().map(CustomWfDraftAdapter::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        repo.deleteById(id);
    }

    static CustomWfDraftJpaEntity toEntity(CustomWfDraft d) {
        LocalDateTime now = LocalDateTime.now();
        return CustomWfDraftJpaEntity.builder()
                .id(d.id())
                .definitionKey(d.definitionKey())
                .name(d.name())
                .bpmnXml(d.bpmnXml())
                .deployedDefinitionId(d.deployedDefinitionId())
                .deployedVersion(d.deployedVersion())
                .createdAt(d.createdAt() != null ? d.createdAt() : now)
                .updatedAt(d.updatedAt() != null ? d.updatedAt() : now)
                .build();
    }

    static CustomWfDraft toDomain(CustomWfDraftJpaEntity e) {
        return new CustomWfDraft(e.getId(), e.getDefinitionKey(), e.getName(), e.getBpmnXml(),
                e.getDeployedDefinitionId(), e.getDeployedVersion(),
                e.getCreatedAt(), e.getUpdatedAt());
    }
}
