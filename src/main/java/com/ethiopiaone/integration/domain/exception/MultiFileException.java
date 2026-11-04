// domain/exception/MultiFileException.java
package com.ethiopiaone.integration.domain.exception;

import java.util.List;

/**
 * A multi-file upload was refused. Carries the {@link MultiFileErrorCode} and
 * optional per-file validation errors so {@code GlobalExceptionHandler} can answer
 * with the right HTTP status (400 for validation) and field/file details.
 */
public class MultiFileException extends RuntimeException {

    private final MultiFileErrorCode errorCode;
    private final List<FileValidationError> fileErrors;

    public MultiFileException(String message, MultiFileErrorCode errorCode) {
        this(message, errorCode, List.of(), null);
    }

    public MultiFileException(String message, MultiFileErrorCode errorCode, List<FileValidationError> fileErrors) {
        this(message, errorCode, fileErrors, null);
    }

    public MultiFileException(String message, MultiFileErrorCode errorCode, Throwable cause) {
        this(message, errorCode, List.of(), cause);
    }

    public MultiFileException(String message, MultiFileErrorCode errorCode, List<FileValidationError> fileErrors, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.fileErrors = fileErrors != null ? fileErrors : List.of();
    }

    public MultiFileErrorCode getErrorCode() {
        return errorCode;
    }

    public List<FileValidationError> getFileErrors() {
        return fileErrors;
    }
}
