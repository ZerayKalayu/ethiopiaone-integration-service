// domain/model/form/FormSchema.java
package com.ethiopiaone.integration.domain.model.form;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The JSON-Schema-like definition of a public service's dynamic form. Owned by
 * the service catalog (one per process definition / service category). In
 * addition to field specs it carries a variable-mapping that expands validated
 * submitted fields into the typed process variables a BPMN model expects.
 */
@Getter
@Setter
public class FormSchema {

    private String title;

    private List<FormFieldDefinition> fields = new ArrayList<>();

    /** form-data key -> process variable name. Absent entries pass through unchanged. */
    private Map<String, String> variableMapping = new LinkedHashMap<>();

    public Optional<FormFieldDefinition> field(String key) {
        return fields.stream().filter(f -> key.equals(f.getKey())).findFirst();
    }

    public Optional<String> variableNameFor(String formKey) {
        String mapped = variableMapping.get(formKey);
        return Optional.ofNullable(mapped == null || mapped.isBlank() ? formKey : mapped);
    }
}
