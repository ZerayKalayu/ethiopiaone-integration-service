package com.ethiopiaone.integration.domain.exception;

/**
 * A single field-level form validation error, returned to the caller as part
 * of a {@code 400} response body shaped as {@code [{field, message}, ...]}.
 */
public record FormFieldError(String field, String message) {
}
