package com.ethiopiaone.integration.customwf.domain.model;

import java.time.LocalDateTime;

/**
 * A deployed custom-engine process definition. The raw BPMN XML is kept so the
 * engine can re-parse (and so the UI can render it); the parsed in-memory
 * {@link CustomWfProcessModel} is supplied by the parser service at deploy time.
 */
public record CustomWfDefinition(
        Long id,
        String definitionKey,
        String name,
        Integer version,
        String bpmnXml,
        boolean active,
        LocalDateTime deployedAt,
        CustomWfProcessModel model
) {

    public CustomWfDefinition withModel(CustomWfProcessModel model) {
        return new CustomWfDefinition(id, definitionKey, name, version, bpmnXml, active, deployedAt, model);
    }
}