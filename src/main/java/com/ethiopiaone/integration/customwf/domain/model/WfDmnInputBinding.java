package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;

import java.util.Map;

/**
 * Declares how one DMN input clause of a decision is sourced for a package
 * (V40). The shape is discriminated by {@code source}: exactly one of
 * {@code formFieldKey}, the {@code derivedFrom}/{@code derivedMap} pair or
 * {@code constantValue} is populated, mirroring the total
 * {@code chk_wf_dmn_binding_shape} CHECK (A9).
 *
 * <p>{@code derivedFrom} is a process variable <em>name</em>, not an
 * expression; {@code derivedMap} is the value remap and is mandatory for
 * {@code DERIVED}. Both maps are stored as JSONB.</p>
 */
public record WfDmnInputBinding(
        Long id,
        Long packageId,
        String decisionId,
        String inputName,
        WfDmnInputBindingSource source,
        String formFieldKey,
        String derivedFrom,
        Map<String, Object> derivedMap,
        Map<String, Object> constantValue
) {
}
