package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDmnRepository;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfDmnJpaEntity;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.CustomWfDmnJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CustomWfDmnAdapter implements CustomWfDmnRepository {

    private final CustomWfDmnJpaRepository repo;

    @Override
    public CustomWfDmn save(CustomWfDmn d) {
        return toDomain(repo.save(toEntity(d)));
    }

    @Override
    public Optional<CustomWfDmn> findById(Long id) {
        return repo.findById(id).map(CustomWfDmnAdapter::toDomain);
    }

    @Override
    public List<CustomWfDmn> findAll() {
        return repo.findAll().stream().map(CustomWfDmnAdapter::toDomain).toList();
    }

    @Override
    public List<CustomWfDmn> findByDmnKey(String dmnKey) {
        return repo.findByDmnKeyOrderByVersionAsc(dmnKey).stream().map(CustomWfDmnAdapter::toDomain).toList();
    }

    @Override
    public Optional<CustomWfDmn> findLatestActiveByDecisionId(String decisionId) {
        return repo.findLatestActiveByDecisionId(decisionId).map(CustomWfDmnAdapter::toDomain);
    }

    @Override
    public Optional<CustomWfDmn> findByDmnKeyAndStatus(String dmnKey, String status) {
        return repo.findByDmnKeyAndStatus(dmnKey, status).map(CustomWfDmnAdapter::toDomain);
    }

    @Override
    public List<CustomWfDmn> lockByDmnKey(String dmnKey) {
        return repo.lockByDmnKey(dmnKey).stream().map(CustomWfDmnAdapter::toDomain).toList();
    }

    @Override
    public void flush() {
        repo.flush();
    }

    static CustomWfDmnJpaEntity toEntity(CustomWfDmn d) {
        return CustomWfDmnJpaEntity.builder()
                .id(d.id())
                .dmnKey(d.dmnKey())
                .name(d.name())
                .namespace(d.namespace())
                .version(d.version())
                .dmnXml(d.dmnXml())
                .decisionIds(d.decisionIds())
                .status(d.status())
                .active(d.active())
                .deployedAt(d.deployedAt())
                .build();
    }

    static CustomWfDmn toDomain(CustomWfDmnJpaEntity e) {
        return new CustomWfDmn(e.getId(), e.getDmnKey(), e.getName(), e.getNamespace(),
                e.getVersion(), e.getDmnXml(), e.getDecisionIds(), e.getStatus(), e.isActive(), e.getDeployedAt());
    }
}
