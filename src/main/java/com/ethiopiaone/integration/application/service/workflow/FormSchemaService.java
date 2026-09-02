// application/service/workflow/FormSchemaService.java
package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.domain.exception.CitizenApplicationValidationException;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves the dynamic form schema for a public service and validates /
 * expands submitted service form data against it.
 *
 * <p>The schema is owned by the service catalog
 * ({@link WorkflowProperties.ProcessDefinition#getFormSchema()}). When no
 * schema is configured for a service, validation is relaxed (form data is
 * passed through as-is) so existing services keep working unchanged.
 */
@Service
public class FormSchemaService {

    private final WorkflowProperties workflowProperties;

    public FormSchemaService(WorkflowProperties workflowProperties) {
        this.workflowProperties = workflowProperties;
    }

    /**
     * Resolves the form schema for a service definition, matching first on
     * serviceId then serviceCategory.
     */
    public Optional<FormSchema> resolveFor(
            java.util.UUID serviceId,
            String serviceCategory
    ) {
        return workflowProperties.getProcessDefinitions().stream()
                .filter(p -> serviceId != null && serviceId.equals(p.getServiceId()))
                .map(WorkflowProperties.ProcessDefinition::getFormSchema)
                .filter(s -> s != null)
                .findFirst()
                .or(() -> workflowProperties.getProcessDefinitions().stream()
                        .filter(p -> serviceCategory != null
                                && serviceCategory.equalsIgnoreCase(p.getServiceCategory()))
                        .map(WorkflowProperties.ProcessDefinition::getFormSchema)
                        .filter(s -> s != null)
                        .findFirst());
    }

    /**
     * Validates submitted form data against the resolved schema. When the
     * service has no configured schema, validation is a no-op. Throws
     * {@link CitizenApplicationValidationException} listing all violations.
     */
    public void validateServiceFormData(
            java.util.UUID serviceId,
            String serviceCategory,
            Map<String, Object> serviceFormData
    ) {
        Optional<FormSchema> schema = resolveFor(serviceId, serviceCategory);
        if (schema.isEmpty()) {
            return;
        }
        FormSchema formSchema = schema.get();
        List<String> violations = new ArrayList<>();

        for (FormFieldDefinition field : formSchema.getFields()) {
            Object value = serviceFormData == null ? null : serviceFormData.get(field.getKey());
            if ((value == null || (value instanceof String s && s.isBlank()))
                    && field.isRequired()) {
                violations.add("serviceFormData." + field.getKey() + " is required");
                continue;
            }
            if (value == null) {
                continue;
            }
            if (!isTypeValid(field, value)) {
                violations.add("serviceFormData." + field.getKey()
                        + " must be of type " + field.getType().name().toLowerCase());
            } else if (field.getType() == FormFieldType.ENUM
                    && !field.getAllowedValues().isEmpty()
                    && !field.getAllowedValues().contains(value.toString())) {
                violations.add("serviceFormData." + field.getKey()
                        + " must be one of " + field.getAllowedValues());
            } else if (field.getType() == FormFieldType.NUMBER) {
                validateNumber(field, value, violations);
            } else if (field.getType() == FormFieldType.TEXT
                    && field.getMaxLength() != null
                    && value.toString().length() > field.getMaxLength()) {
                violations.add("serviceFormData." + field.getKey()
                        + " must not exceed " + field.getMaxLength() + " characters");
            }
        }

        if (!violations.isEmpty()) {
            throw new CitizenApplicationValidationException(violations);
        }
    }

    /**
     * Expands validated submitted form data into process variables per the
     * schema's variable mapping, coercing values to the declared types. Fields
     * not declared in the schema pass through unchanged (relaxed mode). When no
     * schema is configured, the input map is returned verbatim.
     */
    public Map<String, Object> expandToProcessVariables(
            java.util.UUID serviceId,
            String serviceCategory,
            Map<String, Object> serviceFormData
    ) {
        if (serviceFormData == null || serviceFormData.isEmpty()) {
            return new LinkedHashMap<>();
        }

        Optional<FormSchema> schema = resolveFor(serviceId, serviceCategory);
        if (schema.isEmpty()) {
            return new LinkedHashMap<>(serviceFormData);
        }

        FormSchema formSchema = schema.get();
        Map<String, Object> variables = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : serviceFormData.entrySet()) {
            String varName = formSchema.variableNameFor(entry.getKey())
                    .orElse(entry.getKey());
            FormFieldDefinition field = formSchema.field(entry.getKey()).orElse(null);
            variables.put(varName, field != null ? coerce(field, entry.getValue()) : entry.getValue());
        }
        return variables;
    }

    /**
     * Expands validated form data into a process-typed variable map without
     * also merging the common application metadata (applicationNumber, etc.).
     * Convenience for callers that need only the schema-driven expansion.
     */
    public Map<String, Object> buildServiceVariables(
            java.util.UUID serviceId,
            String serviceCategory,
            Map<String, Object> serviceFormData
    ) {
        return expandToProcessVariables(serviceId, serviceCategory, serviceFormData);
    }

    private boolean isTypeValid(FormFieldDefinition field, Object value) {
        return switch (field.getType()) {
            case TEXT, DATE, ENUM -> value instanceof String;
            case NUMBER -> value instanceof Number;
            case BOOLEAN -> value instanceof Boolean;
        };
    }

    private void validateNumber(FormFieldDefinition field, Object value,
                                List<String> violations) {
        double num = ((Number) value).doubleValue();
        if (field.getMin() != null && num < field.getMin()) {
            violations.add("serviceFormData." + field.getKey()
                    + " must be at least " + field.getMin());
        }
        if (field.getMax() != null && num > field.getMax()) {
            violations.add("serviceFormData." + field.getKey()
                    + " must be at most " + field.getMax());
        }
    }

    private Object coerce(FormFieldDefinition field, Object value) {
        if (field.getType() == FormFieldType.NUMBER && value instanceof Number) {
            return value;
        }
        if (field.getType() == FormFieldType.NUMBER && value instanceof String s) {
            try {
                if (s.contains(".")) {
                    return Double.parseDouble(s);
                }
                return Long.parseLong(s);
            } catch (NumberFormatException ex) {
                return value;
            }
        }
        if (field.getType() == FormFieldType.BOOLEAN && value instanceof String s) {
            return Boolean.parseBoolean(s);
        }
        return value;
    }
}
