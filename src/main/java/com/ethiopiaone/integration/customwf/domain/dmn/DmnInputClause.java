package com.ethiopiaone.integration.customwf.domain.dmn;

/**
 * One input column of a {@link DmnDecisionTable}. {@code expression} is the FEEL
 * input expression evaluated against the process/decision context to produce the
 * value that the rule's unary tests are then matched against.
 */
public record DmnInputClause(String id, String label, String expression, String typeRef) {

    public DmnInputClause {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("input clause " + id + " has no input expression");
        }
        expression = expression.trim();
        label = label == null || label.isBlank() ? expression : label.trim();
    }
}
