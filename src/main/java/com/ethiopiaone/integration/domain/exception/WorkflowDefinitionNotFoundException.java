package com.ethiopiaone.integration.domain.exception;

public class WorkflowDefinitionNotFoundException extends RuntimeException {

    public WorkflowDefinitionNotFoundException(String bpmnProcessId) {
        super("No workflow definition deployed for process id: " + bpmnProcessId);
    }
}
