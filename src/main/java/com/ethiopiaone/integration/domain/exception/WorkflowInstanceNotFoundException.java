package com.ethiopiaone.integration.domain.exception;

public class WorkflowInstanceNotFoundException extends RuntimeException {

    public WorkflowInstanceNotFoundException(Long processInstanceKey) {
        super("No workflow instance found for process instance key: " + processInstanceKey);
    }

    public WorkflowInstanceNotFoundException(String businessKey) {
        super("No workflow instance found for business key: " + businessKey);
    }
}
