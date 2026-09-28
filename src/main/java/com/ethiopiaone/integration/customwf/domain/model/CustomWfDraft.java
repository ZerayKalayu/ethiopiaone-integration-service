package com.ethiopiaone.integration.customwf.domain.model;

import java.time.LocalDateTime;

/**
 * A modeler draft: a freely editable BPMN document owned by the workflow
 * modeler. Unlike {@link CustomWfDefinition} a draft is never executed
 * directly — it is the working copy that gets promoted to a new definition
 * version when the user hits "Deploy". Its XML is stored verbatim and is not
 * required to be valid or complete.
 */
public record CustomWfDraft(
        Long id,
        String definitionKey,
        String name,
        String bpmnXml,
        Long deployedDefinitionId,
        Integer deployedVersion,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public boolean isDeployed() {
        return deployedDefinitionId != null;
    }

    public CustomWfDraft withContent(String name, String bpmnXml, LocalDateTime updatedAt) {
        return new CustomWfDraft(id,
                definitionKey,
                name != null ? name : this.name,
                bpmnXml != null ? bpmnXml : this.bpmnXml,
                deployedDefinitionId,
                deployedVersion,
                createdAt,
                updatedAt);
    }

    public CustomWfDraft withDeployed(Long deployedDefinitionId, Integer deployedVersion,
                                      LocalDateTime updatedAt) {
        return new CustomWfDraft(id, definitionKey, name, bpmnXml,
                deployedDefinitionId, deployedVersion, createdAt, updatedAt);
    }
}
