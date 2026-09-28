package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.FeelEvaluator;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnAggregation;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecision;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionRequirements;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionTable;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationResult;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnInputClause;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnOutputClause;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnRule;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnValueCoercion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The DMN kernel: evaluates a decision table by delegating every cell to a
 * {@link FeelEvaluator} and applying the hit policy itself. Thin on purpose —
 * the only DMN semantics implemented here are rule matching, hit policies and
 * output aggregation; unary tests and expressions come from FEEL.
 *
 * <p>Evaluating a decision also evaluates every decision it declares in a
 * {@code requiredDecision} (depth-first, cycle-guarded) and publishes those
 * results into the shared context, so a table can read a sibling decision's
 * output by variable name exactly as it would in a DRG.
 */
@Service
public class DmnDecisionEvaluator {

    private static final Logger log = LoggerFactory.getLogger(DmnDecisionEvaluator.class);

    private final FeelEvaluator feel;

    public DmnDecisionEvaluator(FeelEvaluator feel) {
        this.feel = feel;
    }

    /** Evaluates {@code decisionId} from {@code graph}, resolving required decisions. */
    public DmnEvaluationResult evaluate(String decisionId, DmnDecisionRequirements graph, Map<String, Object> context) {
        if (graph == null) {
            throw new DmnEvaluationException("No decision requirements graph supplied");
        }
        Map<String, Object> scope = context == null ? new LinkedHashMap<>() : new LinkedHashMap<>(context);
        DmnEvaluationResult result = evaluateInternal(graph.requireDecision(decisionId), graph, scope, new LinkedHashSet<>());
        if (result == null) {
            throw new DmnEvaluationException("Decision '" + decisionId + "' in graph '"
                    + graph.id() + "' produced no result");
        }
        return result;
    }

    private DmnEvaluationResult evaluateInternal(DmnDecision decision,
                                                 DmnDecisionRequirements graph,
                                                 Map<String, Object> scope,
                                                 Set<String> inProgress) {
        if (!inProgress.add(decision.id())) {
            throw new DmnEvaluationException("Cyclic requiredDecision dependency at '" + decision.id()
                    + "' (chain: " + String.join(" -> ", inProgress) + ")");
        }
        try {
            for (String requiredId : decision.requiredDecisionIds()) {
                if (graph.decision(requiredId).isEmpty()) {
                    throw new DmnEvaluationException("Decision '" + decision.id()
                            + "' requires unknown decision '" + requiredId + "'");
                }
                DmnEvaluationResult required = evaluateInternal(
                        graph.requireDecision(requiredId), graph, scope, inProgress);
                if (required != null && required.variableName() != null) {
                    scope.put(required.variableName(), required.singleValue());
                }
            }
            return evaluateTable(decision, scope);
        } finally {
            inProgress.remove(decision.id());
        }
    }

    private DmnEvaluationResult evaluateTable(DmnDecision decision, Map<String, Object> scope) {
        DmnDecisionTable table = decision.table();
        Map<String, Object> inputValues = evaluateInputs(table, scope);
        List<Object> columnValues = new ArrayList<>(inputValues.values());

        List<DmnRule> matches = new ArrayList<>();
        for (DmnRule rule : table.rules()) {
            if (matches(rule, table, columnValues, scope)) {
                matches.add(rule);
                if (stopsAtFirst(table.hitPolicy())) {
                    break;
                }
            }
        }

        validateHitPolicy(decision, table, matches, inputValues);
        Map<String, Object> outputs = computeOutputs(table, matches, scope);
        if (log.isDebugEnabled()) {
            log.debug("DMN '{}' decision '{}': {} of {} rule(s) matched, outputs={}",
                    table.id(), decision.id(), matches.size(), table.rules().size(), outputs);
        }
        return DmnEvaluationResult.of(decision, table.hitPolicy(), outputs,
                matches.stream().map(DmnRule::id).toList(), inputValues);
    }

    /**
     * Evaluates each input column once, in table order, keyed by the FEEL
     * expression it read. Keying rather than keeping a bare list is what lets a
     * failed evaluation report the value behind the failure; two columns sharing
     * an expression are disambiguated by position.
     */
    private Map<String, Object> evaluateInputs(DmnDecisionTable table, Map<String, Object> scope) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < table.inputs().size(); i++) {
            DmnInputClause input = table.inputs().get(i);
            Object raw = feel.evaluateExpression(input.expression(), scope);
            String key = values.containsKey(input.expression())
                    ? input.expression() + "[" + i + "]"
                    : input.expression();
            values.put(key, DmnValueCoercion.coerce(raw, input.typeRef()));
        }
        return values;
    }

    private boolean matches(DmnRule rule, DmnDecisionTable table, List<Object> columnValues, Map<String, Object> scope) {
        for (int i = 0; i < table.inputs().size(); i++) {
            if (rule.isDontCare(i)) {
                continue;
            }
            String unaryTest = rule.inputEntries().get(i);
            if (!feel.matchesUnaryTest(unaryTest, columnValues.get(i), scope)) {
                return false;
            }
        }
        return true;
    }

    private boolean stopsAtFirst(DmnHitPolicy hitPolicy) {
        return hitPolicy == DmnHitPolicy.FIRST || hitPolicy == DmnHitPolicy.PRIORITY;
    }

    private void validateHitPolicy(DmnDecision decision, DmnDecisionTable table, List<DmnRule> matches,
                                  Map<String, Object> inputValues) {
        if (matches.size() < 2) {
            return;
        }
        switch (table.hitPolicy()) {
            case UNIQUE -> throw new DmnEvaluationException("Hit policy UNIQUE in table '" + table.id()
                    + "' matched " + matches.size() + " rules (" + ruleIds(matches)
                    + "); exactly one rule may match ["
                    + DmnEvaluationResult.describeInputs(inputValues) + "]");
            case ANY -> {
                Set<Object> distinct = new LinkedHashSet<>();
                matches.forEach(r -> distinct.add(outputTuple(r, table)));
                if (distinct.size() > 1) {
                    throw new DmnEvaluationException("Hit policy ANY in table '" + table.id()
                            + "' matched " + matches.size() + " rules with conflicting outputs: " + ruleIds(matches)
                            + " [" + DmnEvaluationResult.describeInputs(inputValues) + "]");
                }
            }
            default -> {
                // FIRST/PRIORITY already stopped at the first match; COLLECT* allows many.
            }
        }
    }

    private Map<String, Object> computeOutputs(DmnDecisionTable table, List<DmnRule> matches, Map<String, Object> scope) {
        Map<String, Object> outputs = new LinkedHashMap<>();
        if (matches.isEmpty()) {
            // No rule matched: DMN yields no result. Publish nulls so the caller
            // can distinguish "no match" from "matched but empty".
            table.outputs().forEach(o -> outputs.put(o.name(), null));
            return outputs;
        }
        DmnAggregation aggregation = table.effectiveAggregation();

        if (table.hitPolicy().isCollect()) {
            for (DmnOutputClause output : table.outputs()) {
                List<Object> values = matches.stream()
                        .map(rule -> evaluateOutput(rule, table, output, scope))
                        .toList();
                outputs.put(output.name(), aggregation == DmnAggregation.NONE
                        ? values
                        : aggregation.reduce(values));
            }
            return outputs;
        }

        for (DmnOutputClause output : table.outputs()) {
            outputs.put(output.name(), evaluateOutput(matches.get(0), table, output, scope));
        }
        return outputs;
    }

    private Object evaluateOutput(DmnRule rule, DmnDecisionTable table, DmnOutputClause output, Map<String, Object> scope) {
        if (rule.outputEntries().isEmpty()) {
            return null;
        }
        int index = table.outputs().indexOf(output);
        String entry = index < rule.outputEntries().size() ? rule.outputEntries().get(index) : null;
        if (entry == null || entry.isBlank()) {
            return null;
        }
        if (table.outputs().size() == 1 && "-".equals(entry.trim())) {
            return null;
        }
        return DmnValueCoercion.coerce(feel.evaluateExpression(entry.trim(), scope), output.typeRef());
    }

    /** Distinct output tuple of a rule, used to police the ANY hit policy. */
    private List<Object> outputTuple(DmnRule rule, DmnDecisionTable table) {
        List<Object> tuple = new ArrayList<>();
        for (int i = 0; i < table.outputs().size(); i++) {
            String entry = i < rule.outputEntries().size() ? rule.outputEntries().get(i) : null;
            tuple.add(entry == null || entry.isBlank() ? null : entry.trim());
        }
        return tuple;
    }

    private String ruleIds(List<DmnRule> matches) {
        return matches.stream().map(DmnRule::id).reduce((a, b) -> a + ", " + b).orElse("");
    }
}
