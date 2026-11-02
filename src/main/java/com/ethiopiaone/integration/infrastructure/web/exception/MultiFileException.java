// infrastructure/web/exception/MultiFileException.java
package com.ethiopiaone.integration.infrastructure.web.exception;

/**
 * A multi-file upload was refused. Carries the {@link MultiFileErrorCode} so
 * {@code GlobalExceptionHandler} can answer with the right HTTP status instead
 * of a blanket 500.
 */
public class MultiFileException extends RuntimeException {

    private final MultiFileErrorCode errorCode;

    public MultiFileException(String message, MultiFileErrorCode errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public MultiFileException(String message, MultiFileErrorCode errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public MultiFileErrorCode getErrorCode() {
        return errorCode;
    }
}
