package com.ethiopiaone.integration.domain.exception;

/**
 * Raised when a user management request is well formed as HTTP but cannot be
 * carried out as asked - a blank username, a missing password for a new user,
 * an edit that would change nothing.
 */
public class UserManagementValidationException extends RuntimeException {

    public UserManagementValidationException(String message) {
        super(message);
    }
}
