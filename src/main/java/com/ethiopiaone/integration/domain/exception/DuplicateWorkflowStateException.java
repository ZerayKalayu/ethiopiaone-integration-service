package com.ethiopiaone.integration.domain.exception;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;

public class DuplicateWorkflowStateException extends RuntimeException {

    public DuplicateWorkflowStateException(
            ApplicationStatus status,
            WorkflowStep step
    ) {
        super("Application is already at applicationStatus "
                + status
                + " and workflow step "
                + step);
    }
}
