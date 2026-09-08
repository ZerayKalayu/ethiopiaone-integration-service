package com.ethiopiaone.integration.domain.exception;

/**
 * Raised for service-catalog validation failures (duplicate codes, missing
 * required fields, invalid references). Mapped to 400 in GlobalExceptionHandler.
 */
public class CatalogValidationException extends RuntimeException {

    public CatalogValidationException(String message) {
        super(message);
    }
}
