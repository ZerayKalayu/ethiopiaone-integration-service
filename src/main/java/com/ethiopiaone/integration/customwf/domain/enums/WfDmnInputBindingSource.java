package com.ethiopiaone.integration.customwf.domain.enums;

/**
 * Where a DMN input value comes from. The three values are the closed domain
 * of {@code wf_dmn_input_binding.source} (A9): {@code FORM_FIELD} reads
 * {@code form_field_key}, {@code DERIVED} reads {@code derived_from} through
 * {@code derived_map} and {@code CONSTANT} reads {@code constant_value}.
 * Exactly one shape is permitted per row.
 */
public enum WfDmnInputBindingSource {
    FORM_FIELD,
    DERIVED,
    CONSTANT
}
