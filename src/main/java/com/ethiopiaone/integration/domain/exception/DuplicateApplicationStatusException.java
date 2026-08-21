package com.ethiopiaone.integration.domain.exception;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;

public class DuplicateApplicationStatusException extends RuntimeException {

    public DuplicateApplicationStatusException(
            ApplicationStatus status
    ) {
        super("Application is already in applicationStatus: " + status);
    }
}