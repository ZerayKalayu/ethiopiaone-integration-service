package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceTransition;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for the custom-engine instance transition history
 * (Operate-style state trace).
 */
public interface CustomWfInstanceTransitionRepository {

    CustomWfInstanceTransition save(CustomWfInstanceTransition transition);

    List<CustomWfInstanceTransition> findByInstanceKey(String instanceKey);

    Optional<CustomWfInstanceTransition> findById(Long id);
}
