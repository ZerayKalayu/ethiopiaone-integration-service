package com.ethiopiaone.integration.domain.exception;

/**
 * Raised when a service-catalog entity (sector, category, service, type,
 * document) cannot be found by id. Mapped to 404 in GlobalExceptionHandler.
 */
public class CatalogNotFoundException extends RuntimeException {

    public CatalogNotFoundException(String resource, Object id) {
        super("No " + resource + " found for id: " + id);
    }

    public CatalogNotFoundException(String message) {
        super(message);
    }
}
