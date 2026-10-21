package com.ethiopiaone.integration.domain.exception;

/**
 * Thrown when a caller attempts to WRITE (claim, complete, resubmit) against a
 * workflow task that still lives in the retired Camunda/Zeebe mirror tables
 * ({@code workflow_task} / {@code workflow_instance}).
 *
 * <p>The legacy engine has been removed, so such a task cannot be advanced.
 * Reads (worklist, open tasks, task detail) keep working so the historical rows
 * remain visible until the data migration in Phase D moves them onto the Malam
 * engine.
 *
 * <p>Mapped to HTTP 409 CONFLICT by {@code GlobalExceptionHandler} — the
 * request is well-formed but conflicts with the current engine state.
 */
public class LegacyEngineRetiredException extends RuntimeException {

    public LegacyEngineRetiredException(String message) {
        super(message);
    }

    public LegacyEngineRetiredException(long userTaskKey, String applicationNumber) {
        super("Task " + userTaskKey + " belongs to the retired Camunda engine and can no longer be written to"
                + (applicationNumber == null || applicationNumber.isBlank()
                        ? "."
                        : "; its application " + applicationNumber + " still runs on legacy data.")
                + " It will become actionable again once its application is migrated to the Malam engine.");
    }
}
