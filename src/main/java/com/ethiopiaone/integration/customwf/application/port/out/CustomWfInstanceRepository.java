package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for custom-engine process instances.
 */
public interface CustomWfInstanceRepository {

    CustomWfInstance save(CustomWfInstance instance);

    Optional<CustomWfInstance> findById(Long id);

    Optional<CustomWfInstance> findByInstanceKey(String instanceKey);

    List<CustomWfInstance> findAll();

    List<CustomWfInstance> findByStatus(CustomWfInstanceStatus status);

    long countByDefinitionId(Long definitionId);
}