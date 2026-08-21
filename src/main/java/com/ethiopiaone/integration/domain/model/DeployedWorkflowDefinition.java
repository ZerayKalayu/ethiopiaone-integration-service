package com.ethiopiaone.integration.domain.model;

/**
 * Result of deploying a BPMN resource to the workflow engine.
 */
public record DeployedWorkflowDefinition(
        String bpmnProcessId,
        long processDefinitionKey,
        int version,
        String resourceName
) {
}
