package com.ethiopiaone.integration.customwf.infrastructure.engine.handler;

import com.ethiopiaone.integration.customwf.application.port.out.CustomServiceTaskHandler;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.decision.DecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.decision.DecisionResult;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationResult;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
public class CustomDecisionEvalHandler implements CustomServiceTaskHandler {

    public static final String TOPIC = "decision-eval";
    public static final String HEADER_DECISION_ID = "decisionId";
    public static final String HEADER_RESULT_VARIABLE = "resultVariable";
    public static final String DEFAULT_RESULT_VARIABLE = "decision";

    private final CustomWfDmnService dmnService;
    private final DmnDecisionEvaluator dmnEvaluator;
    private final CustomWfInstanceRepository instanceRepository;
    private final WfDmnInputBindingRepository bindingRepository;

    public CustomDecisionEvalHandler(CustomWfDmnService dmnService, DmnDecisionEvaluator dmnEvaluator,
                                     CustomWfInstanceRepository instanceRepository,
                                     WfDmnInputBindingRepository bindingRepository) {
        this.dmnService = dmnService;
        this.dmnEvaluator = dmnEvaluator;
        this.instanceRepository = instanceRepository;
        this.bindingRepository = bindingRepository;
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

        Map<String, Object> resolvedVariables = resolveDmnInputs(instanceKey, decisionId, variables);

        return DecisionEvaluator.supports(decisionId)
                ? evaluateBuiltIn(decisionId, resultVariable, resolvedVariables)
                : evaluateStoredDmn(decisionId, resultVariable, resolvedVariables, instanceKey, elementId);
    }

    private Map<String, Object> resolveDmnInputs(String instanceKey, String decisionId, Map<String, Object> variables) {
        Optional<CustomWfInstance> instanceOpt = instanceRepository.findByInstanceKey(instanceKey);
        if (instanceOpt.isEmpty()) {
            log.warn("decision-eval: instance not found for key '{}', passing variables through", instanceKey);
            return variables;
        }

        CustomWfInstance instance = instanceOpt.get();
        Long packageId = instance.packageId();
        if (packageId == null) {
            return variables;
        }

        List<WfDmnInputBinding> bindings = bindingRepository.findByPackage(packageId).stream()
                .filter(b -> decisionId.equals(b.decisionId()))
                .toList();

        if (bindings.isEmpty()) {
            log.debug("decision-eval: no bindings for package {} decision '{}', passing variables through", packageId, decisionId);
            return variables;
        }

        Map<String, Object> resolved = new HashMap<>(variables);
        for (WfDmnInputBinding binding : bindings) {
            Object value = resolveBindingValue(binding, variables);
            if (value != null) {
                resolved.put(binding.inputName(), value);
            }
        }
        return resolved;
    }

    private Object resolveBindingValue(WfDmnInputBinding binding, Map<String, Object> variables) {
        WfDmnInputBindingSource source = binding.source();
        if (source == null) {
            return null;
        }

        return switch (source) {
            case FORM_FIELD -> {
                String formFieldKey = binding.formFieldKey();
                yield formFieldKey != null ? variables.get(formFieldKey) : null;
            }
            case CONSTANT -> binding.constantValue();
            case DERIVED -> {
                String derivedFrom = binding.derivedFrom();
                Map<String, Object> derivedMap = binding.derivedMap();
                if (derivedFrom == null || derivedMap == null) {
                    yield null;
                }
                Object sourceValue = variables.get(derivedFrom);
                if (sourceValue == null) {
                    yield null;
                }
                String key = sourceValue.toString();
                yield derivedMap.getOrDefault(key, sourceValue);
            }
        };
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

    private DmnEvaluationResult evaluateOrFail(CustomWfDmn dmn, String decisionId, Map<String, Object> variables,
                                              String instanceKey, String elementId) {
        try {
            return dmnEvaluator.evaluate(decisionId, dmnService.parse(dmn), variables);
        } catch (DmnEvaluationException e) {
            throw new CustomWorkflowException(where(dmn, decisionId, instanceKey, elementId)
                    + " could not be evaluated: " + e.getMessage());
        }
    }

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
