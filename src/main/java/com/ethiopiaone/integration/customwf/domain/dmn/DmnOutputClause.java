package com.ethiopiaone.integration.customwf.domain.dmn;

/**
 * One output column of a {@link DmnDecisionTable}. {@code name} is the variable
 * name the result is published under; for a single-output table it is also what
 * the {@code resultVariable} of a called decision receives.
 */
public record DmnOutputClause(String id, String name, String label, String typeRef) {

    public DmnOutputClause {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("output clause " + id + " has no name");
        }
        name = name.trim();
        label = label == null || label.isBlank() ? name : label.trim();
    }
}
