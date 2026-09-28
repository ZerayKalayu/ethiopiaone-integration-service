package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for custom-engine process definitions (BPMN XML).
 */
public interface CustomWfDefinitionRepository {

    CustomWfDefinition save(CustomWfDefinition definition);

    Optional<CustomWfDefinition> findById(Long id);

    List<CustomWfDefinition> findByDefinitionKey(String definitionKey);

    Optional<CustomWfDefinition> findLatestActive(String definitionKey);

    List<CustomWfDefinition> findAllDefinitions();

    void deleteById(Long id);
}