package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceTransitionRepository;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTransitionType;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceTransition;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfInstanceTransitionJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfInstanceTransitionJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CustomWfInstanceTransitionAdapter
        implements CustomWfInstanceTransitionRepository {

    private final CustomWfInstanceTransitionJpaRepository repo;

    @Override
    public CustomWfInstanceTransition save(CustomWfInstanceTransition t) {
        return toDomain(repo.save(toEntity(t)));
    }

    @Override
    public List<CustomWfInstanceTransition> findByInstanceKey(String instanceKey) {
        return repo.findByInstanceKeyOrderByOccurredAtAsc(instanceKey)
                .stream().map(CustomWfInstanceTransitionAdapter::toDomain).toList();
    }

    @Override
    public Optional<CustomWfInstanceTransition> findById(Long id) {
        return repo.findById(id).map(CustomWfInstanceTransitionAdapter::toDomain);
    }

    static CustomWfInstanceTransitionJpaEntity toEntity(CustomWfInstanceTransition t) {
        return CustomWfInstanceTransitionJpaEntity.builder()
                .id(t.id())
                .instanceKey(t.instanceKey())
                .fromStatus(t.fromStatus() == null ? null : t.fromStatus().name())
                .toStatus(t.toStatus().name())
                .transition(t.transition().name())
                .elementId(t.elementId())
                .message(t.message())
                .occurredAt(t.occurredAt())
                .build();
    }

    static CustomWfInstanceTransition toDomain(CustomWfInstanceTransitionJpaEntity e) {
        return new CustomWfInstanceTransition(
                e.getId(),
                e.getInstanceKey(),
                e.getFromStatus() == null ? null : CustomWfInstanceStatus.valueOf(e.getFromStatus()),
                CustomWfInstanceStatus.valueOf(e.getToStatus()),
                CustomWfTransitionType.valueOf(e.getTransition()),
                e.getElementId(),
                e.getMessage(),
                e.getOccurredAt());
    }
}
