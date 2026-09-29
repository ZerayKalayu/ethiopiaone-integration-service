package com.ethiopiaone.integration.customwf.infrastructure.web.controller;

import com.ethiopiaone.integration.customwf.application.service.FormDefinitionService;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The V40 {@code form_definition} catalog: a versioned, per-service citizen form.
 *
 * <p>Write-only in this step. {@code FormSchemaService} and
 * {@code GET /api/v1/catalog/services/{id}/form-schema} still resolve forms from
 * YAML, so nothing a citizen submits is validated against a form created here
 * until the runtime read path moves over — that is P6a. Publishing a form
 * therefore cannot change a live application's behaviour, and this controller
 * says so rather than leaving it implied.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/forms")
@RequiredArgsConstructor
public class FormDefinitionController {

    private final FormDefinitionService formService;

    /**
     * Creates a DRAFT form version against a catalog service. 400 when no
     * {@code public_service} row matches, which is A1's "no orphan forms" rule
     * reported as a request error instead of a foreign-key violation.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<FormResponse> create(@Valid @RequestBody CreateFormRequest request) {
        log.info("Creating DRAFT form for service {} type {}", request.serviceId(), request.serviceType());
        FormDefinition created = formService.create(request.serviceId(), request.serviceType(),
                request.title(), toFields(request.fields()), request.variableMapping());
        return ResponseEntity.status(HttpStatus.CREATED).body(FormResponse.of(created));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<List<FormResponse>> list() {
        return ResponseEntity.ok(formService.list().stream().map(FormResponse::of).toList());
    }

    /**
     * Publishes the form. Retires the incumbent of the same
     * {@code (service_id, service_type)} in the same transaction, because
     * {@code uq_form_definition_published} permits exactly one live row there.
     */
    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<FormResponse> publish(@PathVariable Long id) {
        return ResponseEntity.ok(FormResponse.of(formService.publish(id)));
    }

    private static List<FormFieldDefinition> toFields(List<FieldRequest> requests) {
        if (requests == null) {
            return List.of();
        }
        return requests.stream().map(FieldRequest::toDomain).toList();
    }

    @ExceptionHandler(CustomWorkflowException.class)
    public ResponseEntity<Map<String, String>> handleCustomWorkflow(CustomWorkflowException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    /**
     * @param serviceType optional type <em>code</em>; omitted means the form
     *                    applies to every type of the service
     */
    public record CreateFormRequest(
            @NotNull UUID serviceId,
            String serviceType,
            String title,
            List<@Valid FieldRequest> fields,
            Map<String, String> variableMapping
    ) {
    }

    /**
     * One field, mirroring {@code FormFieldDefinition} — the shape already stored
     * in {@code fields} JSONB, reused rather than reinvented.
     */
    public record FieldRequest(
            @NotBlank String key,
            String label,
            String type,
            boolean required,
            List<String> allowedValues,
            Double min,
            Double max,
            Integer maxLength
    ) {

        FormFieldDefinition toDomain() {
            FormFieldDefinition field = new FormFieldDefinition();
            field.setKey(key);
            field.setLabel(label);
            if (type != null && !type.isBlank()) {
                // FormFieldType.valueOf throws on an unknown name, which the
                // advice maps to a 500. A typo in a request body is a 400.
                FormFieldType resolved;
                try {
                    resolved = FormFieldType.valueOf(type.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    throw new CustomWorkflowException("Field '" + key + "' has unknown type '" + type
                            + "'; expected one of " + Arrays.toString(FormFieldType.values()));
                }
                field.setType(resolved);
            }
            field.setRequired(required);
            if (allowedValues != null) {
                field.setAllowedValues(allowedValues);
            }
            field.setMin(min);
            field.setMax(max);
            field.setMaxLength(maxLength);
            return field;
        }
    }

    public record FormResponse(
            Long id,
            UUID serviceId,
            String serviceType,
            Integer version,
            String title,
            String status,
            List<String> fieldKeys
    ) {

        static FormResponse of(FormDefinition form) {
            return new FormResponse(form.id(), form.serviceId(), form.serviceType(), form.version(),
                    form.title(), form.status().name(),
                    form.fields().stream()
                            .map(FormFieldDefinition::getKey)
                            .filter(k -> k != null && !k.isBlank())
                            .toList());
        }
    }
}
