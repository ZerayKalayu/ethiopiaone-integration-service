package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.WfPackageDmnRepository;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.WfPackageDmnJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * JPA adapter for the {@code wf_package_dmn} join. The entity, the Spring Data
 * repository and the MapStruct mapper were all written by the V40 step; only the
 * application-facing port was missing, and this is the only implementation of it.
 */
@Component
@RequiredArgsConstructor
public class WfPackageDmnAdapter implements WfPackageDmnRepository {

    private final WfPackageDmnJpaRepository repo;
    private final WfPackageDmnPersistenceMapper mapper;

    @Override
    public List<WfPackageDmn> findByPackage(Long packageId) {
        return repo.findByPackageIdOrderByDmnIdAsc(packageId).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WfPackageDmn> saveAll(List<WfPackageDmn> links) {
        return repo.saveAll(links.stream().map(mapper::toEntity).toList())
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public void deleteByPackage(Long packageId) {
        repo.deleteAll(repo.findByPackageIdOrderByDmnIdAsc(packageId));
    }
}
