package com.ethiopiaone.integration.customwf.domain.decision;

import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DecisionEvaluatorTest {

    private static Map<String, Object> vars(String businessType, Object shareCapital,
                                            Boolean taxCleared, Boolean backgroundCleared) {
        Map<String, Object> v = new HashMap<>();
        if (businessType != null) {
            v.put("businessType", businessType);
        }
        if (shareCapital != null) {
            v.put("shareCapital", shareCapital);
        }
        if (taxCleared != null) {
            v.put("taxCleared", taxCleared);
        }
        if (backgroundCleared != null) {
            v.put("backgroundCleared", backgroundCleared);
        }
        return v;
    }

    private static DecisionResult eval(Map<String, Object> v) {
        return DecisionEvaluator.evaluate(DecisionEvaluator.BUSINESS_ELIGIBILITY, v);
    }

    @Test
    void approvesCorporationWithSufficientCapital() {
        DecisionResult result = eval(vars("corporation", 250000, true, true));

        assertThat(result.decision()).isEqualTo("approved");
        assertThat(result.decisionId()).isEqualTo("businessEligibility");
        assertThat(result.reason()).isNotBlank();
    }

    @Test
    void approvesPartnershipAndSoleAtOrAboveMinimums() {
        assertThat(eval(vars("partnership", 50000, true, true)).decision()).isEqualTo("approved");
        assertThat(eval(vars("sole_proprietorship", 10000, true, true)).decision()).isEqualTo("approved");
    }

    @Test
    void rejectsCorporationBelowMinimumCapital() {
        DecisionResult result = eval(vars("corporation", 20000, true, true));

        assertThat(result.decision()).isEqualTo("rejected");
        assertThat(result.reason()).contains("100,000");
    }

    @Test
    void rejectsPartnershipBelowMinimumCapital() {
        DecisionResult result = eval(vars("partnership", 49999, true, true));

        assertThat(result.decision()).isEqualTo("rejected");
        assertThat(result.reason()).contains("50,000");
    }

    @Test
    void rejectsSoleProprietorshipBelowMinimumCapital() {
        DecisionResult result = eval(vars("sole_proprietorship", 9999, true, true));

        assertThat(result.decision()).isEqualTo("rejected");
        assertThat(result.reason()).contains("10,000");
    }

    @Test
    void rejectsWhenTaxCheckFailsEvenWithHighCapital() {
        DecisionResult result = eval(vars("corporation", 500000, false, true));

        assertThat(result.decision()).isEqualTo("rejected");
        assertThat(result.reason()).contains("Tax");
    }

    @Test
    void rejectsWhenBackgroundCheckFails() {
        DecisionResult result = eval(vars("partnership", 900000, true, false));

        assertThat(result.decision()).isEqualTo("rejected");
        assertThat(result.reason()).contains("Background");
    }

    @Test
    void taxCheckWinsOverBackgroundCheckWhenBothFail() {
        DecisionResult result = eval(vars("corporation", 10, false, false));

        assertThat(result.decision()).isEqualTo("rejected");
        assertThat(result.reason()).contains("Tax");
    }

    @Test
    void missingChecksDoNotReject() {
        DecisionResult result = eval(vars("corporation", 250000, null, null));

        assertThat(result.decision()).isEqualTo("approved");
    }

    @Test
    void missingShareCapitalDoesNotRejectOnCapitalRules() {
        DecisionResult result = eval(vars("corporation", null, true, true));

        assertThat(result.decision()).isEqualTo("approved");
    }

    @Test
    void unknownBusinessTypeFallsThroughToApproved() {
        DecisionResult result = eval(vars("cooperative", 1, true, true));

        assertThat(result.decision()).isEqualTo("approved");
    }

    @Test
    void coercesIntegerAndStringCapital() {
        assertThat(eval(vars("corporation", 20000, true, true)).decision()).isEqualTo("rejected");
        assertThat(eval(vars("sole_proprietorship", "9999", true, true)).decision()).isEqualTo("rejected");
        assertThat(eval(vars("sole_proprietorship", "10000", true, true)).decision()).isEqualTo("approved");
        assertThat(eval(vars("partnership", "not-a-number", true, true)).decision()).isEqualTo("approved");
    }

    @Test
    void coercesStringBooleanFlags() {
        assertThat(eval(vars("corporation", 250000, Boolean.FALSE, null)).decision()).isEqualTo("rejected");
        Map<String, Object> v = vars("corporation", 250000, null, null);
        v.put("taxCleared", "false");
        assertThat(eval(v).decision()).isEqualTo("rejected");
    }

    @Test
    void toleratesNullVariables() {
        assertThat(eval(null).decision()).isEqualTo("approved");
    }

    @Test
    void rejectsUnknownDecisionId() {
        assertThatThrownBy(() -> DecisionEvaluator.evaluate("noSuchDecision", Map.of()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("noSuchDecision");
    }

    @Test
    void rejectsMissingDecisionId() {
        assertThatThrownBy(() -> DecisionEvaluator.evaluate(null, Map.of()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("decisionId");
        assertThatThrownBy(() -> DecisionEvaluator.evaluate("  ", Map.of()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("decisionId");
    }
}
