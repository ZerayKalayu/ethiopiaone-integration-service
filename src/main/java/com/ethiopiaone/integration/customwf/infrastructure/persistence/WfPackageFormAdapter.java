package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.WfPackageFormRepository;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageForm;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.WfPackageFormJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * JPA adapter for the {@code wf_package_form} join (V45). Structure mirrors
 * {@link WfPackageDmnAdapter}: entity and Spring Data repository declare the
 * composite key, this class is the only implementation of the application port.
 */
@Component
@RequiredArgsConstructor
public class WfPackageFormAdapter implements WfPackageFormRepository {

    private final WfPackageFormJpaRepository repo;
    private final WfPackageFormPersistenceMapper mapper;

    @Override
    public List<WfPackageForm> findByPackage(Long packageId) {
        return repo.findByPackageIdOrderByFormIdAsc(packageId).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WfPackageForm> saveAll(List<WfPackageForm> links) {
        return repo.saveAll(links.stream().map(mapper::toEntity).toList())
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public void deleteByPackage(Long packageId) {
        repo.deleteAll(repo.findByPackageIdOrderByFormIdAsc(packageId));
    }
}
