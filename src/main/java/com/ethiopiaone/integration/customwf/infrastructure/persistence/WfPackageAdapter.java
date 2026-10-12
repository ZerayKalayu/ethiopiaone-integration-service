package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.WfPackageJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class WfPackageAdapter implements WfPackageRepository {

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
    public List<WfPackage> list() {
        return repo.findAll().stream().map(mapper::toDomain).toList();
    }
}
