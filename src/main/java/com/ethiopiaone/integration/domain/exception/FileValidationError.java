package com.ethiopiaone.integration.domain.exception;

public record FileValidationError(
        String fileName,
        String error,
        String code
) {}
