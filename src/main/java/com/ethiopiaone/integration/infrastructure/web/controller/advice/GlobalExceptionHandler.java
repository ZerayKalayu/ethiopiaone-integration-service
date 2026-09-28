// infrastructure/web/controller/GlobalExceptionHandler.java
package com.ethiopiaone.integration.infrastructure.web.controller.advice;

import com.ethiopiaone.integration.domain.exception.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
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

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception ex) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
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