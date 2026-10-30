package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * A versioned citizen-facing form for a public service (V40). {@code serviceId}
 * anchors the form to a real catalog service (no orphan forms) and
 * {@code serviceType} is the optional uppercase type <em>code</em> the form is
 * scoped to; {@code null} means the form applies to every type of the service
 * (the Business Registration case).
 *
 * <p>{@code fields} is the full forms-js JSON Schema, stored as JSONB.</p>
 *
 * <p>{@code formKey} (V45) is the stable identity a BPMN user task names in
 * {@code <ethio:formDefinition formKey="..."/>}. {@code null} on rows authored
 * before V45, which stay reachable only by {@code (serviceId, serviceType)}.
 * Unique among PUBLISHED rows ({@code uq_form_definition_key_published}).</p>
 */
public record FormDefinition(
        Long id,
        UUID serviceId,
        String serviceType,
        String formKey,
        Integer version,
        String title,
        Map<String, Object> fields,
        Map<String, String> variableMapping,
        FormDefinitionStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<String> fieldOrder
) {

    public FormDefinition {
        // Map.copyOf rejects null keys and values, and a forms-js document
        // converted to JSON Schema can legitimately contain either (an unset
        // label arrives as `null`, not as an absent key). Filtering here turns a
        // client payload into a 500 the caller cannot act on into a stored form
        // that simply has no value for that field.
        fields = nullSafeValues(fields);
        variableMapping = nullSafeEntries(variableMapping);
    }

    private static Map<String, Object> nullSafeValues(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return source.entrySet().stream()
                .filter(e -> e.getKey() != null && e.getValue() != null)
                .collect(java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static Map<String, String> nullSafeEntries(Map<String, String> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return source.entrySet().stream()
                .filter(e -> e.getKey() != null && e.getValue() != null)
                .collect(java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
