package com.ethiopiaone.integration.customwf.domain.dmn;

import java.util.List;

/**
 * A single rule: one unary test per input column, one output entry per output
 * column. Entries are held as raw DMN text; interpreting them is the evaluator's
 * job (unary tests via {@code evalUnaryTests}, output entries as FEEL).
 */
public record DmnRule(String id, List<String> inputEntries, List<String> outputEntries) {

    public DmnRule {
        if (inputEntries == null) {
            inputEntries = List.of();
        }
        if (outputEntries == null) {
            outputEntries = List.of();
        }
        inputEntries = List.copyOf(inputEntries);
        outputEntries = List.copyOf(outputEntries);
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("rule has no id");
        }
    }

    /** Don't-care cell: matches regardless of the input value. */
    public boolean isDontCare(int column) {
        if (column >= inputEntries.size()) {
            return true;
        }
        String entry = inputEntries.get(column);
        return entry == null || entry.isBlank() || "-".equals(entry.trim());
    }
}
