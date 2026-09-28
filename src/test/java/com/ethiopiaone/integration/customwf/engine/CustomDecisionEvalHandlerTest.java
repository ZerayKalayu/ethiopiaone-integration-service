package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomDecisionEvalHandler;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomDecisionEvalHandlerTest {

    private final CustomDecisionEvalHandler handler = new DecisionEvalHarness().handler();

    @Test
    void supportsOnlyDecisionEvalTopic() {
        assertThat(handler.supports("decision-eval")).isTrue();
        assertThat(handler.supports("send-email")).isFalse();
        assertThat(handler.supports("tax-checker")).isFalse();
    }

    @Test
    void writesDecisionVariableByDefault() {
        Map<String, Object> result = handler.execute(
                "decision-eval", "inst-1", "BusinessRuleTask_Eligibility",
                Map.of("businessType", "corporation", "shareCapital", 250000,
                        "taxCleared", true, "backgroundCleared", true),
                Map.of("decisionId", "businessEligibility"));

        assertThat(result)
                .containsEntry("decision", "approved")
                .containsEntry("decisionId", "businessEligibility")
                .containsEntry("decisionReason", "All eligibility checks passed");
    }

    @Test
    void writesCustomResultVariableWhenConfigured() {
        Map<String, Object> result = handler.execute(
                "decision-eval", "inst-1", "RuleTask",
                Map.of("businessType", "corporation", "shareCapital", 20000,
                        "taxCleared", true, "backgroundCleared", true),
                Map.of("decisionId", "businessEligibility", "resultVariable", "eligibilityResult"));

        assertThat(result)
                .containsEntry("eligibilityResult", "rejected")
                .containsEntry("decisionId", "businessEligibility");
        assertThat(result).doesNotContainKey("decision");
    }

    @Test
    void propagatesFailureSoEngineRaisesIncident() {
        assertThatThrownBy(() -> handler.execute(
                "decision-eval", "inst-1", "RuleTask", Map.of(), Map.of()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("decisionId");

        assertThatThrownBy(() -> handler.execute(
                "decision-eval", "inst-1", "RuleTask", Map.of(), Map.of("decisionId", "ghostDecision")))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("ghostDecision");
    }
}
