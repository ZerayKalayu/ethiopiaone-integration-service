package com.ethiopiaone.integration.customwf.domain.dmn;

import java.util.List;

/**
 * A decision inside a decision requirements graph. {@code variableName} is the
 * name this decision's output is published under so dependent decisions (via
 * {@code requiredDecision}) can read it from the shared evaluation context.
 */
public record DmnDecision(String id,
                          String name,
                          String variableName,
                          String variableTypeRef,
                          List<DmnRequirement> requirements,
                          DmnDecisionTable table) {

    public DmnDecision {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("decision has no id");
        }
        name = name == null || name.isBlank() ? id : name.trim();
        requirements = requirements == null ? List.of() : List.copyOf(requirements);
        if (table == null) {
            throw new IllegalArgumentException("decision '" + id + "' has no decision table "
                    + "(only decision tables are supported; literal expressions are not)");
        }
    }

    public List<String> requiredDecisionIds() {
        return requirements.stream()
                .filter(r -> r.kind() == DmnRequirement.Kind.DECISION)
                .map(DmnRequirement::ref)
                .toList();
    }
}
