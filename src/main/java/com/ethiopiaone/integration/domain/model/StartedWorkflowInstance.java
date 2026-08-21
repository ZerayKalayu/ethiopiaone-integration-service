package com.ethiopiaone.integration.domain.model;

/**
 * Result of starting a new process instance on the workflow engine.
 */
public record StartedWorkflowInstance(
        String bpmnProcessId,
        long processInstanceKey,
        long processDefinitionKey,
        int version
) {
}
