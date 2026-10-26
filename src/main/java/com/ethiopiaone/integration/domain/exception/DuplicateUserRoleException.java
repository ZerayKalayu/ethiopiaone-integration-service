package com.ethiopiaone.integration.domain.exception;

/**
 * Raised when a role assignment would duplicate an existing one. The table
 * stores one row per (username, workflow_role) pair and the pair is unique, so
 * a second assignment is a conflict, not a validation failure.
 */
public class DuplicateUserRoleException extends RuntimeException {

    public DuplicateUserRoleException(String username, String workflowRole) {
        super("User '" + username + "' already holds the role '" + workflowRole + "'.");
    }
}
