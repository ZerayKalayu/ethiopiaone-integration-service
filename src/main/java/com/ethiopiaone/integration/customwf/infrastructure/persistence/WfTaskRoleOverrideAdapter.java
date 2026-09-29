package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.WfTaskRoleOverrideRepository;
import com.ethiopiaone.integration.customwf.domain.model.WfTaskRoleOverride;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.WfTaskRoleOverrideJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class WfTaskRoleOverrideAdapter implements WfTaskRoleOverrideRepository {

    private final WfTaskRoleOverrideJpaRepository repo;
    private final WfTaskRoleOverridePersistenceMapper mapper;

    @Override
    public List<WfTaskRoleOverride> findByPackage(Long packageId) {
        return repo.findByPackageIdOrderByIdAsc(packageId).stream().map(mapper::toDomain).toList();
    }
}
