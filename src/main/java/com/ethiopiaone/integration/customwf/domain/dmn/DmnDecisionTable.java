package com.ethiopiaone.integration.customwf.domain.dmn;

import java.util.List;

/**
 * A DMN decision table: an ordered list of {@link DmnRule}s over
 * {@link DmnInputClause} columns, producing {@link DmnOutputClause} values under
 * a {@link DmnHitPolicy}.
 */
public record DmnDecisionTable(String id,
                               DmnHitPolicy hitPolicy,
                               DmnAggregation aggregation,
                               List<DmnInputClause> inputs,
                               List<DmnOutputClause> outputs,
                               List<DmnRule> rules) {

    public DmnDecisionTable {
        if (hitPolicy == null) {
            throw new IllegalArgumentException("decision table " + id + " has no hit policy");
        }
        if (aggregation == null) {
            aggregation = DmnAggregation.NONE;
        }
        inputs = inputs == null ? List.of() : List.copyOf(inputs);
        outputs = outputs == null ? List.of() : List.copyOf(outputs);
        rules = rules == null ? List.of() : List.copyOf(rules);
        if (inputs.isEmpty()) {
            throw new IllegalArgumentException("decision table " + id + " has no input clauses");
        }
        if (outputs.isEmpty()) {
            throw new IllegalArgumentException("decision table " + id + " has no output clauses");
        }
        if (rules.isEmpty()) {
            throw new IllegalArgumentException("decision table " + id + " has no rules");
        }
    }

    /** DmnAggregation actually applied, resolving the hit policy's implied default. */
    public DmnAggregation effectiveAggregation() {
        return DmnAggregation.effective(hitPolicy, aggregation);
    }

    public DmnOutputClause output(String name) {
        return outputs.stream()
                .filter(o -> o.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new DmnEvaluationException(
                        "Decision table " + id + " has no output named '" + name + "'"));
    }

    public DmnInputClause input(String expressionOrLabel) {
        return inputs.stream()
                .filter(i -> i.expression().equals(expressionOrLabel) || i.label().equals(expressionOrLabel))
                .findFirst()
                .orElseThrow(() -> new DmnEvaluationException(
                        "Decision table " + id + " has no input '" + expressionOrLabel + "'"));
    }
}
