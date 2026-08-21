package com.ethiopiaone.integration.domain.exception;

public class InsufficientWorkflowRoleException extends RuntimeException {

    public InsufficientWorkflowRoleException(String assignee, String requiredRole) {
        super("User '" + assignee + "' does not have the required role '" + requiredRole
                + "' to act on this task");
    }
}
