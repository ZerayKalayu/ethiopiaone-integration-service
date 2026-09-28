package com.ethiopiaone.integration.customwf.domain.decision;

import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Built-in decision tables for the custom engine's {@code decision-eval} node.
 * Pure and unit-testable — no Spring, no persistence. Ported 1:1 from the
 * Camunda {@code businessEligibility} DMN (hit policy FIRST): any failed check
 * rejects, otherwise approve. Missing inputs never reject (DMN don't-care /
 * non-matching unary-test semantics), so partially filled applications fall
 * through to approval exactly as they do on the Camunda engine.
 */
public final class DecisionEvaluator {

    public static final String BUSINESS_ELIGIBILITY = "businessEligibility";

    private static final BigDecimal CORP_MIN_CAPITAL = new BigDecimal("100000");
    private static final BigDecimal PARTNERSHIP_MIN_CAPITAL = new BigDecimal("50000");
    private static final BigDecimal SOLE_MIN_CAPITAL = new BigDecimal("10000");

    private DecisionEvaluator() {
    }

    /**
     * Whether this built-in table owns {@code decisionId}. Lets a caller fall
     * through to the DB-backed DMN store for every other decision id instead of
     * treating "not built in" as an error.
     */
    public static boolean supports(String decisionId) {
        return BUSINESS_ELIGIBILITY.equals(decisionId);
    }

    public static DecisionResult evaluate(String decisionId, Map<String, Object> variables) {
        if (decisionId == null || decisionId.isBlank()) {
            throw new CustomWorkflowException("decision-eval: no decisionId configured on the node");
        }
        Map<String, Object> vars = variables == null ? Map.of() : variables;
        return switch (decisionId) {
            case BUSINESS_ELIGIBILITY -> businessEligibility(vars);
            default -> throw new CustomWorkflowException("decision-eval: unknown decision '" + decisionId + "'");
        };
    }

    private static DecisionResult businessEligibility(Map<String, Object> vars) {
        if (Boolean.FALSE.equals(asBoolean(vars.get("taxCleared")))) {
            return rejected("Tax clearance check failed");
        }
        if (Boolean.FALSE.equals(asBoolean(vars.get("backgroundCleared")))) {
            return rejected("Background check failed");
        }
        String businessType = asString(vars.get("businessType"));
        BigDecimal shareCapital = asDecimal(vars.get("shareCapital"));
        if (shareCapital != null) {
            if ("corporation".equals(businessType) && shareCapital.compareTo(CORP_MIN_CAPITAL) < 0) {
                return rejected("Corporation share capital below 100,000");
            }
            if ("partnership".equals(businessType) && shareCapital.compareTo(PARTNERSHIP_MIN_CAPITAL) < 0) {
                return rejected("Partnership share capital below 50,000");
            }
            if ("sole_proprietorship".equals(businessType) && shareCapital.compareTo(SOLE_MIN_CAPITAL) < 0) {
                return rejected("Sole proprietorship share capital below 10,000");
            }
        }
        return new DecisionResult(BUSINESS_ELIGIBILITY, "approved", "All eligibility checks passed");
    }

    private static DecisionResult rejected(String reason) {
        return new DecisionResult(BUSINESS_ELIGIBILITY, "rejected", reason);
    }

    private static Boolean asBoolean(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof String s) {
            if ("true".equalsIgnoreCase(s)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(s)) {
                return Boolean.FALSE;
            }
        }
        return null;
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private static BigDecimal asDecimal(Object value) {
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return new BigDecimal(s.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
