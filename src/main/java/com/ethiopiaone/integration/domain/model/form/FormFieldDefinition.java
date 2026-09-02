// domain/model/form/FormFieldDefinition.java
package com.ethiopiaone.integration.domain.model.form;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Declarative specification of a single field in a public service's dynamic
 * form. The service catalog carries a list of these per service definition so
 * that (a) incoming {@code serviceFormData} can be validated and (b) the
 * frontend can render the appropriate input control per service.
 */
@Getter
@Setter
public class FormFieldDefinition {

    /** Key used inside the submitted {@code serviceFormData} map. */
    private String key;

    /** Human readable label for the field. */
    private String label;

    /** Logical type controlling validation and rendering. */
    private FormFieldType type = FormFieldType.TEXT;

    /** Whether a value is mandatory. */
    private boolean required = false;

    /** For {@link FormFieldType#ENUM}: the allowed raw values. */
    private List<String> allowedValues = new ArrayList<>();

    /** For {@link FormFieldType#NUMBER}: inclusive minimum (optional). */
    private Double min;

    /** For {@link FormFieldType#NUMBER}: inclusive maximum (optional). */
    private Double max;

    /** Max length for text fields (optional). */
    private Integer maxLength;
}
