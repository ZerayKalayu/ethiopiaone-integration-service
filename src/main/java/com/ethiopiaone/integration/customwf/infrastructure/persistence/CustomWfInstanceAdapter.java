package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfInstanceJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfInstanceJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CustomWfInstanceAdapter
        implements com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository {

    private final CustomWfInstanceJpaRepository repo;

    @Override
    public CustomWfInstance save(CustomWfInstance i) {
        return toDomain(repo.save(toEntity(i)));
    }

    @Override
    public Optional<CustomWfInstance> findById(Long id) {
        return repo.findById(id).map(CustomWfInstanceAdapter::toDomain);
    }

    @Override
    public Optional<CustomWfInstance> findByInstanceKey(String instanceKey) {
        return repo.findByInstanceKey(instanceKey).map(CustomWfInstanceAdapter::toDomain);
    }

    @Override
    public List<CustomWfInstance> findAll() {
        return repo.findAll().stream().map(CustomWfInstanceAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfInstance> findByStatus(CustomWfInstanceStatus status) {
        return repo.findByStatusOrderByStartedAtDesc(status.name())
                .stream().map(CustomWfInstanceAdapter::toDomain).toList();
    }

    @Override
    public long countByDefinitionId(Long definitionId) {
        return repo.countByDefinitionId(definitionId);
    }

    static CustomWfInstanceJpaEntity toEntity(CustomWfInstance i) {
        return CustomWfInstanceJpaEntity.builder()
                .id(i.id())
                .instanceKey(i.instanceKey())
                .definitionId(i.definitionId())
                .definitionKey(i.definitionKey())
                .definitionVersion(i.definitionVersion())
                .businessKey(i.businessKey())
                .status(i.status().name())
                .variables(i.variables())
                .startedAt(i.startedAt())
                .endedAt(i.endedAt())
                .incidentElementId(i.incidentElementId())
                .incidentMessage(i.incidentMessage())
                .packageId(i.packageId())
                .build();
    }

    static CustomWfInstance toDomain(CustomWfInstanceJpaEntity e) {
        return new CustomWfInstance(e.getId(), e.getInstanceKey(), e.getDefinitionId(),
                e.getDefinitionKey(), e.getDefinitionVersion(), e.getBusinessKey(),
                CustomWfInstanceStatus.valueOf(e.getStatus()),
                e.getVariables() == null ? Map.of() : e.getVariables(),
                e.getStartedAt(), e.getEndedAt(),
                e.getIncidentElementId(), e.getIncidentMessage(), e.getPackageId());
    }
}