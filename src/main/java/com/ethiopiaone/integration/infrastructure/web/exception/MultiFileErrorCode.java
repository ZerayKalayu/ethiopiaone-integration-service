// infrastructure/web/exception/MultiFileErrorCode.java
package com.ethiopiaone.integration.infrastructure.web.exception;

/**
 * Machine-readable reasons a multi-file upload was refused. The API returns the
 * code next to the message so the UI can react without parsing prose.
 */
public enum MultiFileErrorCode {

    /** No file was sent, or the multipart part was empty. */
    FILE_EMPTY("multi.file.empty", 400),
    /** One file is larger than the per-file limit. */
    FILE_TOO_LARGE("multi.file.too_large", 413),
    /** The batch is larger than the per-field total limit. */
    TOTAL_SIZE_EXCEEDED("multi.file.total_size_exceeded", 413),
    /** The batch would exceed the per-field file count. */
    TOO_MANY_FILES("multi.file.too_many", 400),
    /** The same content appears twice in one batch. */
    DUPLICATE_FILE("multi.file.duplicate", 409),
    /** The file's media type is not in the field's accept list. */
    INVALID_FILE_TYPE("multi.file.invalid_type", 415),
    /** The requested field key is missing or blank. */
    INVALID_FIELD_KEY("multi.file.invalid_field_key", 400),
    /** The file does not exist (or does not belong to this submission). */
    FILE_NOT_FOUND("multi.file.not_found", 404),
    /** Storage (MinIO) refused the write. */
    STORAGE_FAILURE("multi.file.storage_failure", 502);

    private final String code;
    private final int httpStatus;

    MultiFileErrorCode(String code, int httpStatus) {
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public String getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
