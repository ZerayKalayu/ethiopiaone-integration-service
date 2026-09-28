// infrastructure/web/dto/catalog/ServiceFormSchemaResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.catalog;

import java.util.List;
import java.util.UUID;

/**
 * The dynamic form schema exposed to the frontend for a catalog service,
 * optionally narrowed to a service type. {@code configured} is false when the
 * service has no form schema yet (the UI falls back to a free-form JSON editor);
 * {@code fields} is empty in that case.
 */
public record ServiceFormSchemaResponse(
        UUID serviceId,
        String serviceCategory,
        String bpmnProcessId,
        String type,
        String title,
        boolean configured,
        List<Field> fields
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