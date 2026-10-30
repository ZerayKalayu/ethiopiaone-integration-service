// infrastructure/web/dto/catalog/ServiceFormSchemaResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.catalog;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The dynamic form schema exposed to the frontend for a catalog service,
 * optionally narrowed to a service type. {@code configured} is false when the
 * service has no form schema yet (the UI falls back to a free-form JSON editor);
 * {@code fields} is empty in that case.
 *
 * <p>{@code formSchema} (P4) carries the raw JSON Schema of the service's
 * PUBLISHED package form whenever the package-scoped DB path resolved, so the
 * citizen /apply page can render it with form-js instead of the lossy
 * TEXT-only {@code fields} flattening; {@code formKey} is that form's stable
 * key. Both are {@code null} on the YAML fallback, where {@code fields} stays
 * the renderer.</p>
 */
public record ServiceFormSchemaResponse(
        UUID serviceId,
        String serviceCategory,
        String bpmnProcessId,
        String type,
        String title,
        boolean configured,
        List<Field> fields,
        Map<String, Object> formSchema,
        String formKey,
        Integer formVersion,
        String formStatus
) {

    public record Field(
            String key,
            String label,
            String type,
            boolean required,
            List<String> allowedValues,
            Double min,
            Double max,
            Integer maxLength
    ) {
    }
}