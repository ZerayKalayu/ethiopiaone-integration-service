package com.ethiopiaone.integration.domain.exception;

import java.util.List;

/**
 * Thrown when task completion variables fail form-schema validation (unknown
 * fields, missing required fields, type mismatches, conditional-required
 * violations). Mapped to HTTP 400 with a field-level error list.
 */
public class FormValidationException extends RuntimeException {

    private final List<FormFieldError> errors;

    public FormValidationException(List<FormFieldError> errors) {
        super(errors.stream()
                .map(e -> e.field() + ": " + e.message())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Form validation failed"));
        this.errors = errors;
    }

    public List<FormFieldError> getErrors() {
        return errors;
    }
}
