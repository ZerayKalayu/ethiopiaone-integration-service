package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomDecisionEvalHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.ethiopiaone.integration.customwf.engine.DecisionEvalHarness.feeTableXml;
import static com.ethiopiaone.integration.customwf.engine.DecisionEvalHarness.passportInputs;
import static com.ethiopiaone.integration.customwf.engine.DecisionEvalHarness.twoOutputTableXml;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The DMN-store path of {@code decision-eval}: a decision id the built-in table
 * does not know is resolved against {@code custom_wf_dmn} and evaluated by the
 * DMN kernel. The engine-level contract these pin down is that a
 * {@code <businessRuleTask>} pointing at a deployed {@code .dmn} produces the
 * decision's output variables and no incident — the thing that used to fail
 * with "unknown decision 'Decision_ServiceFee'".
 */
class CustomDecisionEvalDmnStoreTest {

    private DecisionEvalHarness harness;
    private CustomDecisionEvalHandler handler;

    @BeforeEach
    void setUp() {
        harness = new DecisionEvalHarness();
        handler = harness.handler();
    }

    @Nested
    @DisplayName("deploy")
    class Deploy {

        @Test
        void recordsKeyNameNamespaceVersionAndDecisionIds() {
            CustomWfDmn dmn = harness.deploy(feeTableXml("5000", "UNIQUE"));

            assertThat(dmn.id()).isNotNull();
            assertThat(dmn.dmnKey()).isEqualTo("Fee_Definitions");
            assertThat(dmn.name()).isEqualTo("Fee Table");
            assertThat(dmn.namespace()).isEqualTo("http://ethiopiaone.io/dmn");
            assertThat(dmn.version()).isEqualTo(1);
            assertThat(dmn.active()).isTrue();
            assertThat(dmn.decisionIds()).containsExactly("Decision_ServiceFee");
            assertThat(dmn.holdsDecision("Decision_ServiceFee")).isTrue();
            assertThat(dmn.holdsDecision("Decision_Other")).isFalse();
        }

        @Test
        void reDeployingTheSameGraphAppendsAVersionInsteadOfOverwriting() {
            harness.deploy(feeTableXml("5000", "UNIQUE"));
            CustomWfDmn second = harness.deploy(feeTableXml("6000", "UNIQUE"));

            assertThat(second.version()).isEqualTo(2);
            assertThat(harness.dmnService().list()).hasSize(2);
        }

        @Test
        void aRejectedDocumentIsADeployTimeErrorNotAnIncident() {
            assertThatThrownBy(() -> harness.deploy("<definitions><decision/></definitions>"))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("DMN document rejected");
        }
    }

    @Nested
    @DisplayName("evaluate from the store")
    class Evaluate {

        @Test
        void publishesTheOutputClauseAndTheEvaluationTrace() {
            harness.deploy(feeTableXml("5000", "UNIQUE"));

            Map<String, Object> out = handler.execute("decision-eval", "inst-1",
                    "BusinessRuleTask_CalculateFee",
                    passportInputs("NEW PASSPORT", "NORMAL"),
                    Map.of("decisionId", "Decision_ServiceFee", "resultVariable", "serviceFee"));

            assertThat(DecisionEvalHarness.numeric(out.get("serviceFee"))).isEqualTo(5000d);
            assertThat(out)
                    .containsEntry("decisionId", "Decision_ServiceFee")
                    .containsEntry("decisionDmnKey", "Fee_Definitions")
                    .containsEntry("decisionDmnVersion", 1)
                    .containsEntry("decisionHitPolicy", "UNIQUE");
            assertThat(out.get("decisionMatchedRules")).isEqualTo(java.util.List.of("Rule_1"));
            assertThat((String) out.get("decisionReason")).contains("Rule_1").contains("5000");
        }

        @Test
        void aNoMatchIsAnIncidentThatNamesTheInputsItSaw() {
            // The old behaviour published no output value and returned normally, so
            // the instance carried on with a null fee and no incident to explain it.
            harness.deploy(feeTableXml("5000", "UNIQUE"));

            assertThatThrownBy(() -> handler.execute("decision-eval", "inst-1", "RuleTask",
                    passportInputs("DIPLOMAT", null),
                    Map.of("decisionId", "Decision_ServiceFee", "resultVariable", "serviceFee")))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("Decision_ServiceFee")
                    .hasMessageContaining("Fee_Definitions")
                    .hasMessageContaining("RuleTask")
                    .hasMessageContaining("inst-1")
                    .hasMessageContaining("matched no rule")
                    .hasMessageContaining("applicationType=DIPLOMAT")
                    .hasMessageContaining("processingOption=null")
                    .hasMessageContaining("null inputs [processingOption]");
        }

        @Test
        void resultVariableAliasesTheSingleOutputValue() {
            harness.deploy(feeTableXml("25000", "UNIQUE"));

            Map<String, Object> out = handler.execute("decision-eval", "inst-1", "RuleTask",
                    passportInputs("NEW PASSPORT", "NORMAL"),
                    Map.of("decisionId", "Decision_ServiceFee", "resultVariable", "feeAmount"));

            assertThat(DecisionEvalHarness.numeric(out.get("feeAmount"))).isEqualTo(25000d);
            // the output clause keeps its own DMN name as well
            assertThat(DecisionEvalHarness.numeric(out.get("serviceFee"))).isEqualTo(25000d);
        }

        @Test
        void everyOutputClauseIsPublishedWhenTheTableHasSeveral() {
            harness.deploy(twoOutputTableXml());

            Map<String, Object> out = handler.execute("decision-eval", "inst-1", "RuleTask",
                    Map.of("flag", true),
                    Map.of("decisionId", "Decision_TwoOutputs", "resultVariable", "alpha"));

            assertThat(out).containsEntry("alpha", "yes").containsEntry("decisionId", "Decision_TwoOutputs");
            assertThat(DecisionEvalHarness.numeric(out.get("beta"))).isEqualTo(1d);
        }

        @Test
        void newestDeploymentOfAGraphWins() {
            harness.deploy(feeTableXml("5000", "UNIQUE"));
            harness.deploy(feeTableXml("7500", "UNIQUE"));

            Map<String, Object> out = handler.execute("decision-eval", "inst-1", "RuleTask",
                    passportInputs("NEW PASSPORT", "NORMAL"),
                    Map.of("decisionId", "Decision_ServiceFee"));

            assertThat(DecisionEvalHarness.numeric(out.get("serviceFee"))).isEqualTo(7500d);
            assertThat(out).containsEntry("decisionDmnVersion", 2);
        }

        @Test
        void aDeactivatedGraphStopsResolving() {
            CustomWfDmn dmn = harness.deploy(feeTableXml("5000", "UNIQUE"));
            harness.dmnService().deactivate(dmn.id());

            assertThat(harness.dmnService().resolve("Decision_ServiceFee")).isEmpty();
            assertThatThrownBy(() -> handler.execute("decision-eval", "inst-1", "RuleTask",
                    passportInputs("NEW PASSPORT", "NORMAL"),
                    Map.of("decisionId", "Decision_ServiceFee")))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("Decision_ServiceFee");
        }
    }

    @Nested
    @DisplayName("precedence and failure")
    class Precedence {

        @Test
        void theBuiltInTableStillOwnsBusinessEligibilityEvenIfTheStoreAlsoHasIt() {
            // A deployed graph must not silently take over a decision id that is
            // already running in production with different semantics.
            harness.deploy(feeTableXml("5000", "UNIQUE").replace(
                    "id=\"Decision_ServiceFee\"", "id=\"businessEligibility\"")
                    .replace("name=\"serviceFee\"", "name=\"decision\""));

            Map<String, Object> out = handler.execute("decision-eval", "inst-1", "RuleTask",
                    Map.of("businessType", "corporation", "shareCapital", 250000,
                            "taxCleared", true, "backgroundCleared", true),
                    Map.of("decisionId", "businessEligibility"));

            assertThat(out)
                    .containsEntry("decision", "approved")
                    .containsEntry("decisionReason", "All eligibility checks passed");
            assertThat(out).doesNotContainKey("decisionDmnKey");
        }

        @Test
        void anUnknownDecisionListsWhatIsActuallyCallable() {
            harness.deploy(feeTableXml("5000", "UNIQUE"));

            assertThatThrownBy(() -> handler.execute("decision-eval", "inst-1", "RuleTask",
                    Map.of(), Map.of("decisionId", "Decision_Ghost")))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("Decision_Ghost")
                    .hasMessageContaining("Decision_ServiceFee");
        }

        @Test
        void aMissingDecisionIdIsRejectedBeforeAnyLookup() {
            assertThatThrownBy(() -> handler.execute("decision-eval", "inst-1", "RuleTask",
                    Map.of(), Map.of()))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("no decisionId");
        }

        @Test
        void aUniqueViolationBecomesAnIncidentNotASilentValue() {
            harness.deploy(feeTableXml("5000", "UNIQUE").replace(
                    "<rule id=\"Rule_1\">",
                    "<rule id=\"Rule_0\"><inputEntry id=\"In0\"><text>\"NEW PASSPORT\"</text></inputEntry>"
                            + "<inputEntry id=\"In0b\"><text>\"NORMAL\"</text></inputEntry>"
                            + "<outputEntry id=\"Out0\"><text>1</text></outputEntry></rule><rule id=\"Rule_1\">"));

            assertThatThrownBy(() -> handler.execute("decision-eval", "inst-1", "RuleTask",
                    passportInputs("NEW PASSPORT", "NORMAL"),
                    Map.of("decisionId", "Decision_ServiceFee")))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("Decision_ServiceFee")
                    .hasMessageContaining("UNIQUE")
                    .hasMessageContaining("Rule_0")
                    .hasMessageContaining("Rule_1")
                    .hasMessageContaining("applicationType=NEW PASSPORT")
                    .hasMessageContaining("null inputs []");
        }
    }

    @Nested
    @DisplayName("the shipped Passport_Service_Fee.dmn")
    class ShippedPassportFeeTable {

        @Test
        void theRealDocumentDeploysAndPricesTheWorkflowsOwnTable() {
            CustomWfDmn dmn = harness.deploy(resource("Passport_Service_Fee.dmn"));

            assertThat(dmn.dmnKey()).isEqualTo("PassportServiceFee_Definitions");
            assertThat(dmn.decisionIds()).containsExactly("Decision_ServiceFee");

            // The (applicationType, reason, processingOption) triples the passport
            // BPMN feeds in, priced by the shipped table.
            assertThat(evaluate("NEW PASSPORT", null, "NORMAL")).isEqualTo(5000d);
            assertThat(evaluate("NEW PASSPORT", null, "2 DAYS")).isEqualTo(25000d);
            assertThat(evaluate("RENEWAL", "EXPIRED", "NORMAL")).isEqualTo(5000d);
            assertThat(evaluate("RENEWAL", "EXPIRED_WITH_CORRECTION", "5 DAYS")).isEqualTo(27500d);
            assertThat(evaluate("LOST PASSPORT", "LOST_WITH_CORRECTION", "NORMAL")).isEqualTo(20500d);
        }

        @Test
        void aLostTwoDayApplicationIsPricedByItsOwnRule() {
            harness.deploy(resource("Passport_Service_Fee.dmn"));

            Map<String, Object> out = price("LOST PASSPORT", "LOST", "2 DAYS");

            assertThat(DecisionEvalHarness.numeric(out.get("serviceFee"))).isEqualTo(33000d);
            assertThat(out.get("decisionMatchedRules")).isEqualTo(List.of("Rule_Lost_2Days"));
        }

        @Test
        void aNewPassportWithNoReasonStillPrices() {
            // A null input is not a failure: the table's '-' column is the table
            // saying "no reason applies", so the missing value must not block it.
            harness.deploy(resource("Passport_Service_Fee.dmn"));

            Map<String, Object> out = price("NEW PASSPORT", null, "NORMAL");

            assertThat(DecisionEvalHarness.numeric(out.get("serviceFee"))).isEqualTo(5000d);
            assertThat(out.get("decisionMatchedRules")).isEqualTo(List.of("Rule_New_Normal"));
        }

        @Test
        void aLostPassportWithNoReasonFailsNamingTheMissingInput() {
            harness.deploy(resource("Passport_Service_Fee.dmn"));

            assertThatThrownBy(() -> price("LOST PASSPORT", null, "NORMAL"))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("Decision_ServiceFee")
                    .hasMessageContaining("matched no rule")
                    .hasMessageContaining("applicationType=LOST PASSPORT")
                    .hasMessageContaining("null inputs [reason]");
        }

        @Test
        void anApplicationTypeOutsideTheTableFailsRatherThanReturningANullFee() {
            harness.deploy(resource("Passport_Service_Fee.dmn"));

            assertThatThrownBy(() -> price("DAMAGED PASSPORT", null, "NORMAL"))
                    .isInstanceOf(CustomWorkflowException.class)
                    .hasMessageContaining("Decision_ServiceFee")
                    .hasMessageContaining("matched no rule")
                    .hasMessageContaining("applicationType=DAMAGED PASSPORT");
        }

        private Object evaluate(String applicationType, String reason, String processingOption) {
            return DecisionEvalHarness.numeric(price(applicationType, reason, processingOption).get("serviceFee"));
        }

        private Map<String, Object> price(String applicationType, String reason, String processingOption) {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("applicationType", applicationType);
            vars.put("processingOption", processingOption);
            if (reason != null) {
                // absent reason must behave like the table's "-" dont-care entry
                vars.put("reason", reason);
            }
            return handler.execute("decision-eval", "inst-fee",
                    "BusinessRuleTask_CalculateFee", vars,
                    Map.of("decisionId", "Decision_ServiceFee", "resultVariable", "serviceFee"));
        }
    }

    private static String resource(String name) {
        try (InputStream in = CustomDecisionEvalDmnStoreTest.class.getClassLoader()
                .getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("Missing test resource: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + name, e);
        }
    }
}
