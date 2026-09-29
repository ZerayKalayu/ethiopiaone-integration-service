package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.WfTaskRoleOverride;

import java.util.List;

/**
 * Persistence port for the package-scoped user-task role overrides.
 */
public interface WfTaskRoleOverrideRepository {

    List<WfTaskRoleOverride> findByPackage(Long packageId);
}
