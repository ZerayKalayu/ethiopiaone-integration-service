package com.ethiopiaone.integration.domain.model;

/**
 * Metadata for a process definition deployed to the Camunda engine, obtained
 * from the engine's process-definition query API. Unlike
 * {@link DeployedWorkflowDefinition} (which describes the result of *our own*
 * deploy call), this represents a definition that may have been deployed
 * externally (e.g. by a client via Camunda Operate / Modeler) and which we
 * are merely discovering.
 */
public record EngineProcessDefinition(
        String bpmnProcessId,
        long processDefinitionKey,
        int version,
        String resourceName,
        String name,
        String tenantId,
        boolean hasStartForm
) {
}
