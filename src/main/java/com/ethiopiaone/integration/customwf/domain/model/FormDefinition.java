package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A versioned citizen-facing form for a public service (V40). {@code serviceId}
 * anchors the form to a real catalog service (no orphan forms) and
 * {@code serviceType} is the optional uppercase type <em>code</em> the form is
 * scoped to; {@code null} means the form applies to every type of the service
 * (the Business Registration case).
 *
 * <p>{@code fields} is the declarative schema array, stored as JSONB, reusing
 * the existing {@link FormFieldDefinition} shape.</p>
 */
public record FormDefinition(
        Long id,
        UUID serviceId,
        String serviceType,
        Integer version,
        String title,
        List<FormFieldDefinition> fields,
        Map<String, String> variableMapping,
        FormDefinitionStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public FormDefinition {
        fields = fields == null ? List.of() : List.copyOf(fields);
        variableMapping = variableMapping == null ? Map.of() : Map.copyOf(variableMapping);
    }
}
