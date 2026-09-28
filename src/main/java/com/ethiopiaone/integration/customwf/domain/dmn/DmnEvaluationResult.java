package com.ethiopiaone.integration.customwf.domain.dmn;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Outcome of evaluating one decision. {@code outputValues} is keyed by output
 * clause name: a single value for a scalar hit policy, or a list for a COLLECT
 * family. {@code matchedRuleIds} is the evaluation trace, in match order, which
 * the engine surfaces for debugging and for the Operate-style decision log.
 * {@code inputValues} is what the table's input expressions actually evaluated
 * to, in table order, so a caller that rejects the outcome can say which value
 * was wrong instead of only that nothing matched.
 */
public record DmnEvaluationResult(String decisionId,
                                  String decisionName,
                                  String variableName,
                                  DmnHitPolicy hitPolicy,
                                  Map<String, Object> outputValues,
                                  List<String> matchedRuleIds,
                                  Map<String, Object> inputValues) {

    public DmnEvaluationResult {
        if (decisionId == null || decisionId.isBlank()) {
            throw new IllegalArgumentException("decisionId is required");
        }
        // A no-match deliberately publishes a null per output clause, so this must be
        // a null-tolerant copy — Map.copyOf would NPE.
        Map<String, Object> copy = new LinkedHashMap<>();
        if (outputValues != null) {
            copy.putAll(outputValues);
        }
        outputValues = Collections.unmodifiableMap(copy);
        // Same for the inputs: an input with no value in the context coerces to null.
        Map<String, Object> inputs = new LinkedHashMap<>();
        if (inputValues != null) {
            inputs.putAll(inputValues);
        }
        inputValues = Collections.unmodifiableMap(inputs);
        matchedRuleIds = matchedRuleIds == null ? List.of() : List.copyOf(matchedRuleIds);
    }

    public static DmnEvaluationResult of(DmnDecision decision,
                                         DmnHitPolicy hitPolicy,
                                         Map<String, Object> outputValues,
                                         List<String> matchedRuleIds,
                                         Map<String, Object> inputValues) {
        return new DmnEvaluationResult(decision.id(), decision.name(), decision.variableName(),
                hitPolicy, outputValues, matchedRuleIds, inputValues);
    }

    public Object value(String outputName) {
        return outputValues.get(outputName);
    }

    /** The single output value, for single-output tables. */
    public Object singleValue() {
        if (outputValues.size() == 1) {
            return outputValues.values().iterator().next();
        }
        return new LinkedHashMap<>(outputValues);
    }

    /** Input names the table saw no value for, in table order. */
    public List<String> nullInputNames() {
        return inputValues.entrySet().stream()
                .filter(e -> e.getValue() == null)
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * The diagnosis of an unusable outcome, in the one wording every failure
     * path uses: what each input evaluated to, and which of them were null.
     */
    public String inputSummary() {
        return describeInputs(inputValues);
    }

    /**
     * Same wording for callers that hold only the inputs — the kernel checks the
     * hit policy before a result exists.
     */
    public static String describeInputs(Map<String, Object> inputValues) {
        Map<String, Object> safe = inputValues == null ? Map.of() : inputValues;
        List<String> nulls = safe.entrySet().stream()
                .filter(e -> e.getValue() == null)
                .map(Map.Entry::getKey)
                .toList();
        return "inputs " + safe + "; null inputs " + nulls;
    }
}
