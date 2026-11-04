// infrastructure/web/controller/GlobalExceptionHandler.java
package com.ethiopiaone.integration.infrastructure.web.controller.advice;

import com.ethiopiaone.integration.domain.exception.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CitizenProfileNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleCitizenNotFound(
            CitizenProfileNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ServiceRequestNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleRequestNotFound(
            ServiceRequestNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ServiceIntegrationNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleIntegrationNotFound(
            ServiceIntegrationNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ServiceNotActiveException.class)
    public ResponseEntity<Map<String, Object>> handleServiceNotActive(
            ServiceNotActiveException ex) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    }

    @ExceptionHandler(IntegrationDisabledException.class)
    public ResponseEntity<Map<String, Object>> handleIntegrationDisabled(
            IntegrationDisabledException ex) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalState(
            IllegalStateException ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<Map<String, Object>> handleSecurity(
            SecurityException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException ex) {
        String errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return error(HttpStatus.BAD_REQUEST, errors);
    }

    // Add to GlobalExceptionHandler.java

    @ExceptionHandler(ServiceApplicationValidationException.class)
    public ResponseEntity<Map<String, Object>> handleServiceApplicationValidation(
            ServiceApplicationValidationException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "applicationStatus", HttpStatus.UNPROCESSABLE_ENTITY.value(),
                "error", "Validation Failed",
                "violations", ex.getViolations()
        ));
    }

    @ExceptionHandler(CitizenApplicationValidationException.class)
    public ResponseEntity<Map<String, Object>> handleCitizenApplicationValidation(
            CitizenApplicationValidationException ex) {
        // Schema-driven form validation failures (required/type/enum/min-max)
        // surface as 422 with the field-level violation list.
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "applicationStatus", HttpStatus.UNPROCESSABLE_ENTITY.value(),
                "error", "Validation Failed",
                "violations", ex.getViolations()
        ));
    }

    @ExceptionHandler(FormValidationException.class)
    public ResponseEntity<Map<String, Object>> handleFormValidation(
            FormValidationException ex) {
        // Task-completion form validation failures surface as 400 with a
        // field-level [{field, message}] error list.
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "applicationStatus", HttpStatus.BAD_REQUEST.value(),
                "error", "Validation Failed",
                "errors", ex.getErrors().stream()
                        .map(e -> Map.of("field", e.field(), "message", e.message()))
                        .toList()
        ));
    }

    @ExceptionHandler(CitizenApplicationNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleCitizenApplicationNotFound(
            CitizenApplicationNotFoundException ex) {

        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(DuplicateApplicationStatusException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateApplicationStatus(
            DuplicateApplicationStatusException ex) {

        return error(HttpStatus.CONFLICT, ex.getMessage());
    }
    @ExceptionHandler(DuplicateWorkflowStateException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateWorkflowState(
            DuplicateWorkflowStateException ex) {

        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(WorkflowDefinitionNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleWorkflowDefinitionNotFound(
            WorkflowDefinitionNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(WorkflowInstanceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleWorkflowInstanceNotFound(
            WorkflowInstanceNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(WorkflowTaskNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleWorkflowTaskNotFound(
            WorkflowTaskNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(LegacyEngineRetiredException.class)
    public ResponseEntity<Map<String, Object>> handleLegacyEngineRetired(
            LegacyEngineRetiredException ex) {
        // The request is well-formed but targets a task owned by the retired
        // Camunda mirror. 409 (not 500) so clients can tell "state conflict"
        // apart from "server fault".
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(CatalogNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleCatalogNotFound(
            CatalogNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(CatalogValidationException.class)
    public ResponseEntity<Map<String, Object>> handleCatalogValidation(
            CatalogValidationException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(InsufficientWorkflowRoleException.class)
    public ResponseEntity<Map<String, Object>> handleInsufficientRole(
            InsufficientWorkflowRoleException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(UserManagementValidationException.class)
    public ResponseEntity<Map<String, Object>> handleUserManagementValidation(
            UserManagementValidationException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleUserNotFound(
            UserNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(DuplicateUserRoleException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateUserRole(
            DuplicateUserRoleException ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    /**
     * A unique-constraint violation is a conflict, not a server fault. Without
     * this it fell through to the generic handler and a duplicate
     * (username, workflow_role) pair surfaced as a 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrityViolation(
            DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMessage());
        return error(HttpStatus.CONFLICT,
                "The change conflicts with an existing record. It may already exist.");
    }

    /**
     * A refused multi-file upload. Returns HTTP 400 with a per-file error list
     * for validation errors so the UI/citizen knows exactly which file failed.
     */
    @ExceptionHandler(MultiFileException.class)
    public ResponseEntity<Map<String, Object>> handleMultiFile(MultiFileException ex) {
        MultiFileErrorCode code = ex.getErrorCode();
        HttpStatus status = HttpStatus.resolve(code.getHttpStatus());
        if (status == null) {
            status = HttpStatus.BAD_REQUEST;
        }
        log.warn("Multi-file upload rejected [{}]: {}", code.getCode(), ex.getMessage());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("applicationStatus", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("code", code.getCode());
        body.put("message", ex.getMessage());
        if (ex.getFileErrors() != null && !ex.getFileErrors().isEmpty()) {
            body.put("errors", ex.getFileErrors());
            body.put("fileErrors", ex.getFileErrors());
            body.put("violations", ex.getFileErrors().stream().map(FileValidationError::error).toList());
        }
        return ResponseEntity.status(status).body(body);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        log.warn("Multi-file upload rejected [multi.file.too_large]: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "applicationStatus", HttpStatus.BAD_REQUEST.value(),
                "error", HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "code", MultiFileErrorCode.TOTAL_SIZE_EXCEEDED.getCode(),
                "message", "The upload exceeds the maximum request size.",
                "errors", List.of(new FileValidationError("request", "The upload exceeds the maximum request size.", MultiFileErrorCode.TOTAL_SIZE_EXCEEDED.getCode()))
        ));
    }


    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception ex) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        // Surface a real, actionable cause instead of a fixed generic sentence
        // so the caller (and the citizen apply UI) can act on it. The full
        // stack stays in the logs; only a concise, redacted cause goes out.
        return error(HttpStatus.INTERNAL_SERVER_ERROR, describeCause(ex));
    }

    private static final int MAX_CAUSE_LENGTH = 300;

    /**
     * Builds a concise, non-null message describing the real cause of an
     * otherwise-unhandled exception: the exception type plus its (redacted,
     * single-line, length-capped) message, or the type alone when there is no
     * message — so the response never degrades to a generic sentence. Database
     * statement fragments are masked so the wire response cannot leak SQL while
     * the operator still sees the full text in the log.
     */
    private String describeCause(Exception ex) {
        String detail = firstNonBlankMessage(ex);
        if (detail == null) {
            return "Unhandled " + ex.getClass().getSimpleName();
        }
        return ex.getClass().getSimpleName() + ": " + sanitize(detail);
    }

    private String firstNonBlankMessage(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            String m = cur.getMessage();
            if (m != null && !m.isBlank()) {
                return m;
            }
            if (cur.getCause() == cur) {
                break;
            }
            cur = cur.getCause();
        }
        return null;
    }

    private String sanitize(String message) {
        String flat = message.replaceAll("\\s+", " ").trim();
        String lower = flat.toLowerCase();
        if (lower.contains("select ") || lower.contains("insert into")
                || lower.contains("update ") || lower.contains(" delete ")
                || lower.contains("create table") || lower.contains("drop table")) {
            return "[database error — see server logs]";
        }
        if (flat.length() > MAX_CAUSE_LENGTH) {
            return flat.substring(0, MAX_CAUSE_LENGTH) + "…";
        }
        return flat;
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "applicationStatus",    status.value(),
                "error",     status.getReasonPhrase(),
                "message",   message
        ));
    }
}
