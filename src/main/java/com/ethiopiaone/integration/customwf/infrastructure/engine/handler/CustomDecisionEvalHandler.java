package com.ethiopiaone.integration.customwf.infrastructure.engine.handler;

import com.ethiopiaone.integration.customwf.application.port.out.CustomServiceTaskHandler;
import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.decision.DecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.decision.DecisionResult;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationResult;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Built-in {@code decision-eval} service-task handler — the custom engine's
 * replacement for Camunda's {@code businessRuleTask}/{@code zeebe:calledDecision}.
 * Reads {@code decisionId} (and optional {@code resultVariable}, default
 * {@code decision}) from the node's task headers and merges the outcome
 * into the instance variables. Any evaluation failure propagates as a runtime
 * exception so the engine raises an incident on the active token — including a
 * decision that matches no rule, which is a failure rather than a null result to
 * carry on with.
 *
 * <p>Two sources back a decision id, tried in this order:
 * <ol>
 *   <li>the built-in table in {@link DecisionEvaluator} — kept first so the
 *       decision ids that already run in production keep their exact current
 *       semantics, untouched by anything that lands in the store;</li>
 *   <li>the DB-backed DMN store ({@code custom_wf_dmn}), evaluated by the DMN
 *       kernel ({@link DmnDecisionEvaluator}). This is what makes a real
 *       {@code .dmn} document callable from a BPMN {@code <businessRuleTask>}.</li>
 * </ol>
 * A decision id neither source knows is an error, not a silent skip: the node
 * is wrong and the instance should sit in INCIDENT until it is fixed.
 */
@Slf4j
@Component
public class CustomDecisionEvalHandler implements CustomServiceTaskHandler {

    public static final String TOPIC = "decision-eval";
    public static final String HEADER_DECISION_ID = "decisionId";
    public static final String HEADER_RESULT_VARIABLE = "resultVariable";
    public static final String DEFAULT_RESULT_VARIABLE = "decision";

    private final CustomWfDmnService dmnService;
    private final DmnDecisionEvaluator dmnEvaluator;

    public CustomDecisionEvalHandler(CustomWfDmnService dmnService, DmnDecisionEvaluator dmnEvaluator) {
        this.dmnService = dmnService;
        this.dmnEvaluator = dmnEvaluator;
    }

    @Override
    public boolean supports(String taskTopic) {
        return TOPIC.equals(taskTopic);
    }

    @Override
    public Map<String, Object> execute(String taskTopic, String instanceKey, String elementId,
                                       Map<String, Object> variables, Map<String, String> customHeaders) {
        String decisionId = customHeaders == null ? null : customHeaders.get(HEADER_DECISION_ID);
        String resultVariable = customHeaders == null ? null : customHeaders.get(HEADER_RESULT_VARIABLE);

        if (decisionId == null || decisionId.isBlank()) {
            throw new CustomWorkflowException("decision-eval: no decisionId configured on the node");
        }
        return DecisionEvaluator.supports(decisionId)
                ? evaluateBuiltIn(decisionId, resultVariable, variables)
                : evaluateStoredDmn(decisionId, resultVariable, variables == null ? Map.of() : variables,
                        instanceKey, elementId);
    }

    private Map<String, Object> evaluateBuiltIn(String decisionId, String resultVariable,
                                                 Map<String, Object> variables) {
        DecisionResult result = DecisionEvaluator.evaluate(decisionId, variables);
        log.info("Custom engine: decision '{}' -> {} ({})", result.decisionId(), result.decision(), result.reason());

        Map<String, Object> output = new HashMap<>();
        output.put(orDefault(resultVariable), result.decision());
        output.put("decisionId", result.decisionId());
        output.put("decisionReason", result.reason());
        return output;
    }

    private Map<String, Object> evaluateStoredDmn(String decisionId, String resultVariable,
                                                   Map<String, Object> variables, String instanceKey,
                                                   String elementId) {
        CustomWfDmn dmn = dmnService.resolve(decisionId)
                .orElseThrow(() -> new CustomWorkflowException("decision-eval: decision '" + decisionId
                        + "' at " + elementId + " (instance " + instanceKey + ") is in neither the built-in"
                        + " table nor the DMN store; deploy it with POST /api/v1/custom-workflows/dmn."
                        + " Known decision ids: " + dmnService.callableDecisionIds()));

        DmnEvaluationResult result = evaluateOrFail(dmn, decisionId, variables, instanceKey, elementId);
        requireOneRule(result, dmn, resultVariable, instanceKey, elementId);
        log.info("Custom engine: decision '{}' from DMN '{}' v{} at {} (instance {}) -> {} via {} [{}]",
                result.decisionId(), dmn.dmnKey(), dmn.version(), elementId, instanceKey,
                result.outputValues(), result.hitPolicy(), String.join(", ", result.matchedRuleIds()));

        Map<String, Object> output = new HashMap<>();
        // A real DMN engine publishes every output clause under its own name;
        // the BPMN resultVariable is then either that name or an alias for the
        // single output value.
        putAllNonNull(output, result.outputValues());
        aliasResultVariable(output, result, resultVariable, elementId, instanceKey);
        output.put("decisionId", result.decisionId());
        output.put("decisionReason", reason(result));
        output.put("decisionHitPolicy", String.valueOf(result.hitPolicy()));
        output.put("decisionMatchedRules", List.copyOf(result.matchedRuleIds()));
        output.put("decisionDmnKey", dmn.dmnKey());
        output.put("decisionDmnVersion", dmn.version());
        return output;
    }

    /**
     * A table that cannot be evaluated at all is an incident, not a silent pass.
     * The kernel already refuses an ambiguous outcome (two rules under UNIQUE);
     * this re-throws it with the node and instance it happened on, so the incident
     * message names what has to be fixed rather than only the DMN in isolation.
     */
    private DmnEvaluationResult evaluateOrFail(CustomWfDmn dmn, String decisionId, Map<String, Object> variables,
                                              String instanceKey, String elementId) {
        try {
            return dmnEvaluator.evaluate(decisionId, dmnService.parse(dmn), variables);
        } catch (DmnEvaluationException e) {
            throw new CustomWorkflowException(where(dmn, decisionId, instanceKey, elementId)
                    + " could not be evaluated: " + e.getMessage());
        }
    }

    /**
     * The node exists to set a variable, so a decision that matches no rule is a
     * failure: continuing would carry the instance on with a null result — a
     * missing fee, a missing approval — and the missing input would surface
     * nowhere until someone read the decision log. The runtime exception is what
     * {@code CustomWorkflowEngineService} turns into an incident on the token.
     *
     * <p>Null inputs alone are not a failure: a NEW passport legitimately prices
     * without a reason, and the table's {@code -} column says so. What matters is
     * whether the table had a rule for the combination it was actually given.
     */
    private void requireOneRule(DmnEvaluationResult result, CustomWfDmn dmn, String resultVariable,
                                String instanceKey, String elementId) {
        if (!result.matchedRuleIds().isEmpty()) {
            return;
        }
        throw new CustomWorkflowException(where(dmn, result.decisionId(), instanceKey, elementId)
                + " matched no rule, so its " + result.outputValues().size() + " output clause(s) are null and '"
                + orDefault(resultVariable) + "' would never be set [" + result.inputSummary()
                + "]. Supply the missing input on the application form, or extend the decision table to cover it.");
    }

    private static String where(CustomWfDmn dmn, String decisionId, String instanceKey, String elementId) {
        return "decision-eval: decision '" + decisionId + "' from DMN '" + dmn.dmnKey() + "' v"
                + dmn.version() + " at " + elementId + " (instance " + instanceKey + ")";
    }

    /**
     * Honours the node's {@code resultVariable}. When the decision already
     * publishes an output clause of that name there is nothing to do; otherwise
     * a single-output table is aliased onto it, which is how the built-in
     * table's one value ends up in the configured variable.
     */
    private void aliasResultVariable(Map<String, Object> output, DmnEvaluationResult result,
                                     String resultVariable, String elementId, String instanceKey) {
        if (resultVariable == null || resultVariable.isBlank() || output.containsKey(resultVariable)) {
            return;
        }
        if (result.outputValues().size() == 1) {
            Object only = result.singleValue();
            if (only != null) {
                output.put(resultVariable, only);
                return;
            }
            // A rule matched but its output entry is blank or '-' — the instance
            // moves on with the variable unset, so say so rather than returning quietly.
            log.warn("Custom engine: decision '{}' matched {} but produced no value for resultVariable '{}'"
                            + " at {} (instance {}); the node may route on a variable that is never set",
                    result.decisionId(), String.join(", ", result.matchedRuleIds()),
                    resultVariable, elementId, instanceKey);
            return;
        }
        log.warn("Custom engine: resultVariable '{}' at {} matches no output clause of decision '{}'"
                        + " (outputs: {}); the node may route on a variable that is never set",
                resultVariable, elementId, result.decisionId(), result.outputValues().keySet());
    }

    /**
     * Human-readable outcome, mirroring what the built-in table publishes as
     * {@code decisionReason} but built from the evaluation trace instead of a
     * hard-coded sentence. A no-match never reaches here — {@link #requireOneRule}
     * has already raised the incident — so this always describes a real match.
     */
    private String reason(DmnEvaluationResult result) {
        return "Decision '" + result.decisionId() + "' (" + result.hitPolicy() + ") matched "
                + String.join(", ", result.matchedRuleIds()) + " -> " + result.outputValues();
    }

    private static void putAllNonNull(Map<String, Object> target, Map<String, Object> outputs) {
        outputs.forEach((name, value) -> {
            if (value != null) {
                target.put(name, value);
            }
        });
    }

    private static String orDefault(String resultVariable) {
        return resultVariable == null || resultVariable.isBlank() ? DEFAULT_RESULT_VARIABLE : resultVariable;
    }
}
