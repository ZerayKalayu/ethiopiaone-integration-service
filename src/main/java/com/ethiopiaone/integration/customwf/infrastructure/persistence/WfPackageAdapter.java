package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.WfPackageJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WfPackageAdapter implements WfPackageRepository {

    /** The two statuses a live workflow can be in; RETIRED is history, not active. */
    private static final Set<WfPackageStatus> ACTIVE_STATUSES =
            Set.of(WfPackageStatus.DRAFT, WfPackageStatus.PUBLISHED);

    private final WfPackageJpaRepository repo;
    private final WfPackagePersistenceMapper mapper;

    @Override
    public WfPackage save(WfPackage pkg) {
        return mapper.toDomain(repo.save(mapper.toEntity(pkg)));
    }

    @Override
    public void flush() {
        repo.flush();
    }

    @Override
    public Optional<WfPackage> findById(Long id) {
        return repo.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<WfPackage> findPublishedByKey(String packageKey) {
        return repo.findTopByPackageKeyAndStatusOrderByVersionDesc(packageKey, WfPackageStatus.PUBLISHED)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<WfPackage> findByKeyAndVersion(String packageKey, Integer version) {
        return repo.findByPackageKeyAndVersion(packageKey, version).map(mapper::toDomain);
    }

    @Override
    public Optional<WfPackage> findActiveByServiceCatalogId(UUID serviceCatalogId) {
        if (serviceCatalogId == null) {
            return Optional.empty();
        }
        return repo.findTopByServiceCatalogIdAndStatusInOrderByVersionDesc(serviceCatalogId, ACTIVE_STATUSES)
                .map(mapper::toDomain);
    }

    @Override
    public List<WfPackage> listActive() {
        return repo.findByStatusIn(ACTIVE_STATUSES).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WfPackage> list() {
        return repo.findAll().stream().map(mapper::toDomain).toList();
    }
}
