package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationResult;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.FeelScalaEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.DecisionDescriptor;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the package descriptor against the models the service actually ships,
 * rather than against re-typed fixtures, so a modeler edit that breaks the
 * descriptor fails here.
 */
class PackageDescriptorParserTest {

    private static final String PASSPORT_BPMN = "custom-passport-process-new.bpmn";
    private static final String PASSPORT_DMN_BPMN = "custom-passport-process-with-dmn.bpmn";
    private static final String SERVICE_FEE_DMN = "Passport_Service_Fee.dmn";

    private static final PackageDescriptorParser PARSER =
            new PackageDescriptorParser(new BpmnXmlParser(), new DmnXmlParser());

    private static String passportBpmn;
    private static String passportDmnBpmn;
    private static String serviceFeeDmn;

    @BeforeAll
    static void loadRealModels() {
        passportBpmn = resource(PASSPORT_BPMN);
        passportDmnBpmn = resource(PASSPORT_DMN_BPMN);
        serviceFeeDmn = resource(SERVICE_FEE_DMN);
    }

    @Test
    void findsAllFiveUserTasksWithTheirCandidateGroups() {
        PackageDescriptor descriptor = PARSER.parse(PASSPORT_BPMN, passportBpmn, List.of());

        assertThat(descriptor.processId()).isEqualTo("custom-passport-process-new");
        assertThat(descriptor.userTasks()).hasSize(5);
        assertThat(descriptor.userTasks())
                .extracting(t -> t.elementId() + "=" + String.join("+", t.candidateGroups()))
                .containsExactly(
                        "Activity_0l9am06=SUPERVISOR",
                        "Activity_0pay001=PAYMENT_OFFICER+SUPERVISOR",
                        "Activity_1272mt7=REVIEWER+SUPERVISOR",
                        "Activity_1ackfqe=RECEPTIONIST+SUPERVISOR",
                        "Citizen_Resubmit=CITIZEN");
    }

    @Test
    void readsConditionVariablesWithoutCountingLiterals() {
        PackageDescriptor descriptor = PARSER.parse(PASSPORT_BPMN, passportBpmn, List.of());

        // "REVIEW"/"PAYMENT"/"SUPERVISOR" are the returnTo values, not variables,
        // and the two boolean gateways reuse docValid/paymentValid/approved.
        assertThat(descriptor.conditionVariables())
                .containsExactly("approved", "docValid", "paymentValid", "rejectPermanently", "returnTo");
    }

    @Test
    void businessRuleTaskResolvesToItsCalledDecision() {
        // BusinessRuleTask_CalculateFee does not exist in custom-passport-process-new.bpmn
        // (that file has zero businessRuleTask elements); it is declared in
        // custom-passport-process-with-dmn.bpmn:58. Parse the file that carries it.
        PackageDescriptor descriptor =
                PARSER.parse(PASSPORT_DMN_BPMN, passportDmnBpmn, List.of(serviceFeeDmn));

        var task = descriptor.serviceTask("BusinessRuleTask_CalculateFee").orElseThrow();
        assertThat(task.name()).isEqualTo("Calculate Service Fee");
        assertThat(task.decisionId()).isEqualTo("Decision_ServiceFee");
        assertThat(task.resultVariable()).isEqualTo("serviceFee");
        assertThat(task.topic()).isEqualTo("decision-eval");

        assertThat(descriptor.decision(task.decisionId())).isPresent();
    }

    @Test
    void serviceTasksCarryTheirTopicAndNoDecisionWhenTheyArePlainJobs() {
        PackageDescriptor descriptor =
                PARSER.parse(PASSPORT_DMN_BPMN, passportDmnBpmn, List.of(serviceFeeDmn));

        var email = descriptor.serviceTask("Email_1received").orElseThrow();
        assertThat(email.topic()).isEqualTo("send-email");
        assertThat(email.decisionId()).isNull();
        assertThat(email.resultVariable()).isNull();

        assertThat(descriptor.serviceTasks())
                .filteredOn(t -> t.decisionId() != null)
                .extracting(t -> t.elementId() + "->" + t.decisionId() + "/" + t.resultVariable())
                .containsExactly("BusinessRuleTask_CalculateFee->Decision_ServiceFee/serviceFee");
    }

    @Test
    void readsEachDecisionsHitPolicyFromTheDmn() {
        PackageDescriptor descriptor = PARSER.parse(PASSPORT_DMN_BPMN, passportDmnBpmn, List.of(serviceFeeDmn));

        assertThat(descriptor.decisions()).hasSize(1);
        DecisionDescriptor decision = descriptor.decision("Decision_ServiceFee").orElseThrow();
        assertThat(decision.name()).isEqualTo("Determine Passport Service Fee");
        assertThat(decision.dmnId()).isEqualTo("PassportServiceFee_Definitions");
        assertThat(decision.hitPolicy()).isEqualTo(DmnHitPolicy.UNIQUE);
    }

    @Test
    void findsTheThreeDmnInputsWithTypeRefAndCandidateValues() {
        PackageDescriptor descriptor = PARSER.parse(PASSPORT_DMN_BPMN, passportDmnBpmn, List.of(serviceFeeDmn));

        DecisionDescriptor decision = descriptor.decision("Decision_ServiceFee").orElseThrow();
        assertThat(decision.inputs()).extracting("name")
                .containsExactly("applicationType", "reason", "processingOption");
        assertThat(decision.inputs()).extracting("typeRef").containsOnly("string");
        assertThat(decision.inputs()).allSatisfy(input -> {
            assertThat(input.candidateValues()).as(input.name()).isNotEmpty();
        });

        assertThat(decision.input("applicationType").orElseThrow().candidateValues())
                .containsExactly("NEW PASSPORT", "RENEWAL", "LOST PASSPORT");
        assertThat(decision.input("reason").orElseThrow().candidateValues())
                .contains("EXPIRED", "PAGE_RUNOUT", "VALID_AND_DAMAGED", "LOST");
        assertThat(decision.input("processingOption").orElseThrow().candidateValues())
                .containsExactly("NORMAL", "2 DAYS", "5 DAYS");
    }

    @Test
    void candidateValuesAreTheVocabularyTheLostPassportFeeRowIsPricedFrom() {
        PackageDescriptor descriptor = PARSER.parse(PASSPORT_DMN_BPMN, passportDmnBpmn, List.of(serviceFeeDmn));

        DecisionDescriptor decision = descriptor.decision("Decision_ServiceFee").orElseThrow();
        assertThat(decision.input("applicationType").orElseThrow().candidateValues())
                .contains("LOST PASSPORT");
        assertThat(decision.input("reason").orElseThrow().candidateValues()).contains("LOST");
        assertThat(decision.input("processingOption").orElseThrow().candidateValues()).contains("2 DAYS");

        // The descriptor stops at the vocabulary, so the price itself is checked
        // through the kernel: LOST PASSPORT / LOST / 2 DAYS is rule Rule_Lost_2Days
        // (Passport_Service_Fee.dmn:186-191) and prices 33000.
        DmnDecisionEvaluator kernel = new DmnDecisionEvaluator(new FeelScalaEvaluator());
        DmnEvaluationResult priced = kernel.evaluate("Decision_ServiceFee",
                new DmnXmlParser().parse(serviceFeeDmn),
                Map.of("applicationType", "LOST PASSPORT", "reason", "LOST", "processingOption", "2 DAYS"));

        assertThat(priced.value("serviceFee")).isEqualTo(new BigDecimal("33000"));
        assertThat(priced.matchedRuleIds()).containsExactly("Rule_Lost_2Days");
    }

    @Test
    void findsTheServiceFeeOutputOnTheDecision() {
        PackageDescriptor descriptor = PARSER.parse(PASSPORT_DMN_BPMN, passportDmnBpmn, List.of(serviceFeeDmn));

        DecisionDescriptor decision = descriptor.decision("Decision_ServiceFee").orElseThrow();
        assertThat(decision.outputs()).hasSize(1);
        assertThat(decision.output("serviceFee").orElseThrow().typeRef()).isEqualTo("number");
    }

    @Test
    void descriptorWithoutDmnCarriesNoDecisions() {
        PackageDescriptor descriptor = PARSER.parse(PASSPORT_BPMN, passportBpmn, null);

        assertThat(descriptor.decisions()).isEmpty();
        assertThat(descriptor.serviceTasks())
                .filteredOn(t -> t.decisionId() != null)
                .isEmpty();
    }

    private static String resource(String name) {
        try (InputStream in = PackageDescriptorParserTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as("classpath resource " + name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + name, e);
        }
    }
}
