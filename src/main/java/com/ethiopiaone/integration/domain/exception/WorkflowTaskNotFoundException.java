package com.ethiopiaone.integration.domain.exception;

public class WorkflowTaskNotFoundException extends RuntimeException {

    public WorkflowTaskNotFoundException(Long userTaskKey) {
        super("No workflow task found for user task key: " + userTaskKey);
    }

    public WorkflowTaskNotFoundException(Long processInstanceKey, String elementId) {
        super("No open workflow task found for element '"
                + elementId
                + "' in process instance "
                + processInstanceKey);
    }
}
