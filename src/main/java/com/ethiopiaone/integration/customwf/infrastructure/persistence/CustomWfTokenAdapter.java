package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTokenState;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfToken;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfTokenJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfTokenJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CustomWfTokenAdapter
        implements com.ethiopiaone.integration.customwf.application.port.out.CustomWfTokenRepository {

    private final CustomWfTokenJpaRepository repo;

    @Override
    public CustomWfToken save(CustomWfToken t) {
        return toDomain(repo.save(toEntity(t)));
    }

    @Override
    public List<CustomWfToken> findByInstanceKey(Long instanceId) {
        return repo.findByInstanceKeyOrderByIdAsc(String.valueOf(instanceId)).stream().map(CustomWfTokenAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfToken> findByInstanceKeyAndState(Long instanceId, CustomWfTokenState state) {
        return repo.findByInstanceKeyAndStateOrderByIdAsc(String.valueOf(instanceId), state.name())
                .stream().map(CustomWfTokenAdapter::toDomain).toList();
    }

    @Override
    public Optional<CustomWfToken> findById(Long id) {
        return repo.findById(id).map(CustomWfTokenAdapter::toDomain);
    }

    static CustomWfTokenJpaEntity toEntity(CustomWfToken t) {
        return CustomWfTokenJpaEntity.builder()
                .id(t.id())
                .instanceKey(String.valueOf(t.instanceId()))
                .elementId(t.elementId())
                .elementType(t.elementType())
                .taskName(t.taskName())
                .candidateGroups(t.candidateGroups())
                .jobType(t.jobType())
                .state(t.state().name())
                .branchId(t.branchId())
                .arrivedAt(t.arrivedAt())
                .completedAt(t.completedAt())
                .build();
    }

    static CustomWfToken toDomain(CustomWfTokenJpaEntity e) {
        return new CustomWfToken(e.getId(), Long.parseLong(e.getInstanceKey()),
                e.getElementId(), e.getElementType(), e.getTaskName(), e.getCandidateGroups(),
                e.getJobType(), CustomWfTokenState.valueOf(e.getState()),
                e.getBranchId(), e.getArrivedAt(), e.getCompletedAt());
    }
}