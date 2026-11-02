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
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.dao.DataIntegrityViolationException;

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
    public ResponseEntity<FormResponse> create(@Valid @RequestBody CreateFormRequest request) {
        log.info("Creating DRAFT form for service {} type {} key {}",
                request.serviceId(), request.serviceType(), request.formKey());
        FormDefinition created = formService.create(request.serviceId(), request.serviceType(),
                request.title(), request.schema(), request.variableMapping(), request.formKey());
        return ResponseEntity.status(HttpStatus.CREATED).body(FormResponse.of(created));
    }

    /**
     * The PUBLISHED form for an authored {@code formKey} (V45) — the read a
     * tasklist or intake page performs for
     * {@code <ethio:formDefinition formKey="..."/>}. 404, not 400: an unresolved
     * key is a stale or mis-authored reference, and the client treats it as
     * "nothing to render here", not as a bad request it should retry.
     */
    @GetMapping("/by-key/{key}")
    public ResponseEntity<?> byKey(@PathVariable String key) {
        try {
            return ResponseEntity.ok(FormResponse.of(formService.getByKey(key), true));
        } catch (CustomWorkflowException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<List<FormResponse>> list() {
        return ResponseEntity.ok(formService.list().stream().map(FormResponse::of).toList());
    }

    /**
     * Publishes the form. Retires the incumbent of the same
     * {@code (service_id, service_type)} in the same transaction, because
     * {@code uq_form_definition_published} permits exactly one live row there.
     */
    @PostMapping("/{id}/publish")
    public ResponseEntity<FormResponse> publish(@PathVariable Long id) {
        return ResponseEntity.ok(FormResponse.of(formService.publish(id)));
    }

    /**
     * Retires a form version, freeing its {@code formKey}. The case this exists
     * for is a service-wide replacement of a legacy typed form: publishing only
     * retires the incumbent of the same {@code (service_id, service_type)}, so a
     * typed row of a different lineage has to be retired first or
     * {@code uq_form_definition_key_published} (global on {@code form_key})
     * makes the replacement unpublishable.
     */
    @PostMapping("/{id}/retire")
    public ResponseEntity<FormResponse> retire(@PathVariable Long id) {
        return ResponseEntity.ok(FormResponse.of(formService.retire(id)));
    }

    /**
     * Detail read. Unlike {@link #list()} this carries the stored
     * {@code schema} and {@code variableMapping}, which is what makes a form
     * loadable back into the modeler's editor instead of only being inspectable
     * by field name. The list endpoint stays metadata-only so the catalog view
     * does not drag every schema over the wire.
     */
    @GetMapping("/{id}")
    public ResponseEntity<FormResponse> get(@PathVariable Long id) {
        FormDefinition form = formService.get(id);
        return ResponseEntity.ok(FormResponse.of(form, true));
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
     * @param formKey     optional stable key (V45) a BPMN user task references;
     *                    upper-cased on write
     */
    public record CreateFormRequest(
            @NotNull UUID serviceId,
            String serviceType,
            String formKey,
            String title,
            Map<String, Object> schema,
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

    /**
     * @param schema the stored JSON Schema, only on the detail read
     * @param variableMapping field key to process variable name, only on the detail read
     */
    public record FormResponse(
            Long id,
            UUID serviceId,
            String serviceType,
            String formKey,
            Integer version,
            String title,
            String status,
            List<String> fieldKeys,
            Map<String, Object> schema,
            Map<String, String> variableMapping
    ) {

        static FormResponse of(FormDefinition form) {
            return of(form, false);
        }

        static FormResponse of(FormDefinition form, boolean withSchema) {
            List<String> keys = fieldKeys(form);
            return new FormResponse(form.id(), form.serviceId(), form.serviceType(), form.formKey(),
                    form.version(), form.title(), form.status().name(), keys,
                    withSchema ? form.fields() : null,
                    withSchema ? form.variableMapping() : null);
        }

        /**
         * Field keys of the stored document, which can be either shape a form
         * author produces:
         *
         * <ul>
         *   <li>a JSON Schema ({@code {"properties": {...}}}), and</li>
         *   <li>a form-js document ({@code {"components": [{key: ...}]}}), which is
         *       what the model's form editor writes and what a task panel has to
         *       render.</li>
         * </ul>
         *
         * Reading only {@code properties} returned an empty list for every
         * form-js document, so a stored form reported no fields at all even
         * though its schema round-tripped intact.
         */
        private static List<String> fieldKeys(FormDefinition form) {
            Map<String, Object> properties = properties(form);
            if (properties != null) {
                return properties.keySet().stream()
                        .filter(k -> k != null && !k.isBlank())
                        .toList();
            }
            Object components = form.fields() != null ? form.fields().get("components") : null;
            if (!(components instanceof List<?> list)) {
                return List.of();
            }
            return list.stream()
                    .filter(Map.class::isInstance)
                    .map(c -> (Map<?, ?>) c)
                    .map(c -> c.get("key"))
                    .filter(k -> k instanceof String s && !s.isBlank())
                    .map(String::valueOf)
                    .distinct()
                    .toList();
        }

        @SuppressWarnings("unchecked")
        private static Map<String, Object> properties(FormDefinition form) {
            Object properties = form.fields() != null ? form.fields().get("properties") : null;
            return properties instanceof Map<?, ?> map ? (Map<String, Object>) map : null;
        }
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleConflict(DataIntegrityViolationException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        HttpStatus status;
        String body;
        if (msg.contains("fk_form_definition_type") || msg.contains("fk_form_definition_service")) {
            status = HttpStatus.BAD_REQUEST;
            body = "Unknown or invalid serviceId/serviceType: the service type must match an existing "
                    + "public_service_type row for that service (service_type is case-sensitive).";
        } else if (msg.contains("uq_form_definition_service_type_draft")) {
            status = HttpStatus.CONFLICT;
            body = "A draft already exists for this form; open and continue it";
        } else {
            status = HttpStatus.CONFLICT;
            body = "The change conflicts with an existing record";
        }
        log.warn("Data integrity violation: {}", msg);
        return ResponseEntity.status(status).body(Map.of("error", body));
    }
}
