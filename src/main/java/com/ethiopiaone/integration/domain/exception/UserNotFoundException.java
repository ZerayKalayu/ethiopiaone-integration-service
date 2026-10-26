package com.ethiopiaone.integration.domain.exception;

/**
 * Raised when a user management request names a user that holds no roles.
 */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String username) {
        super("No user named '" + username + "' was found.");
    }
}
