package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.port.out.CustomServiceTaskHandler;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.application.service.PackageValidator;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageValidationInputs;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport.Finding;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.FeelScalaEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomDecisionEvalHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomSendApplicationEmailHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomSimulationServiceTaskHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the publish gate against the canonical Passport package: the real
 * {@code custom-passport-process-with-dmn.bpmn} and the real
 * {@code Passport_Service_Fee.dmn}, loaded off the classpath, so a modeler edit
 * that makes the package unpublishable fails here rather than in production.
 */
class PackageValidatorTest {

    private static final String PASSPORT_BPMN = "custom-passport-process-with-dmn.bpmn";
    private static final String SERVICE_FEE_DMN = "Passport_Service_Fee.dmn";
    private static final String DECISION = "Decision_ServiceFee";
    private static final String DECISION_ELIGIBILITY = "Decision_Eligibility";
    private static final String FEEDBACK_TOPIC = "send-feedback-that-nothing-handles";

    private static final PackageDescriptorParser PARSER =
            new PackageDescriptorParser(new BpmnXmlParser(), new DmnXmlParser());

    private static String passportBpmn;
    private static String serviceFeeDmn;

    @BeforeAll
    static void loadRealModels() {
        passportBpmn = resource(PASSPORT_BPMN);
        serviceFeeDmn = resource(SERVICE_FEE_DMN);
    }

    // ------------------------------------------------------------------ ERROR 1

    @Test
    void aDmnInputWithNoBindingIsAnErrorNamingThatInput() {
        PackageDescriptor descriptor = passport();

        // No bindings at all: the decision has three inputs and none is an output
        // variable of any task, so all three are unsourced.
        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(DECISION), List.of(), List.of(), List.of(),
                            Set.of()));

        assertThat(report.hasErrors()).isTrue();
        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DMN_INPUT_UNBOUND))
                .extracting(Finding::subject)
                .containsExactly(
                        "Decision_ServiceFee#applicationType",
                        "Decision_ServiceFee#reason",
                        "Decision_ServiceFee#processingOption");

        // The message has to name the input, not just report a count: this is what
        // an author reads to know which column to go and bind.
        assertThat(report.errors())
                .filteredOn(f -> f.subject().equals("Decision_ServiceFee#applicationType"))
                .singleElement()
                .satisfies(f -> assertThat(f.message())
                        .contains("applicationType")
                        .contains(DECISION)
                        .contains("BusinessRuleTask_CalculateFee")
                        .contains("wf_dmn_input_binding"));
    }

    @Test
    void anInputThatIsAnEarlierTaskOutputVariableNeedsNoBinding() {
        // No bindings at all. applicationType and reason are ERRORs, but
        // processingOption is not: a service task earlier in the process publishes
        // it as its resultVariable, which is the second half of check 1.
        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(producerFixture(), new PackageValidationInputs(
                        Set.of(DECISION), List.of(), List.of(), List.of(),
                            Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DMN_INPUT_UNBOUND))
                .extracting(Finding::subject)
                .containsExactly(
                        "Decision_ServiceFee#applicationType",
                        "Decision_ServiceFee#reason");
    }

    // ------------------------------------------------- the clean, fully bound case

    @Test
    void aFullyBoundPackageWithARoleForEveryTaskHasNoErrors() {
        PackageDescriptor descriptor = passport();

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(DECISION),
                        allThreeInputsBound(),
                        List.of(),
                        formWithKeys("applicationType", "reason", "processingOption"),
                            Set.of()));

        assertThat(report.errors())
                .as("every one of the three DMN inputs is bound, the decision is attached, all five user"
                        + " tasks carry candidateGroups, and both topics are registered")
                .isEmpty();
        assertThat(report.isValid()).isTrue();
    }

    @Test
    void aGatewayVariableNothingProducesIsAWarningAndNotAnError() {
        // Same fully-bound package; only the gateway conditions are unaccounted for.
        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(passport(), new PackageValidationInputs(
                        Set.of(DECISION), allThreeInputsBound(), List.of(), List.of(),
                            Set.of()));

        assertThat(report.errors()).isEmpty();
        // approved, docValid, paymentValid, rejectPermanently, returnTo — none is a
        // resultVariable, and none is declared by a DERIVED binding here.
        assertThat(report.warnings())
                .extracting(Finding::subject)
                .containsExactly("approved", "docValid", "paymentValid", "rejectPermanently", "returnTo");
        assertThat(report.warnings())
                .allSatisfy(w -> assertThat(w.code())
                        .isEqualTo(PackageValidator.UNPRODUCED_CONDITION_VARIABLE));
    }

    // ------------------------------------------------------------------ ERROR 2

    @Test
    void aDecisionNoAttachedGraphDeclaresIsAnError() {
        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(passport(), new PackageValidationInputs(
                        Set.of(),                      // nothing attached to the package
                        allThreeInputsBound(), List.of(), List.of(),
                            Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DECISION_NOT_ATTACHED))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.subject()).isEqualTo(DECISION);
                    assertThat(f.message())
                            .contains(DECISION)
                            .contains("BusinessRuleTask_CalculateFee")
                            .contains("wf_package_dmn");
                });
    }

    // ------------------------------------------------------------------ ERROR 3

    @Test
    void aUserTaskWithNoCandidateGroupsAndNoOverrideIsAnError() {
        PackageDescriptor descriptor = orphanRoleFixture();

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(Set.of(), List.of(), List.of(), List.of(), Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.TASK_WITHOUT_ROLE))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.subject()).isEqualTo("UserTask_NoRole");
                    assertThat(f.message()).contains("candidateGroups").contains("wf_task_role_override");
                });
    }

    @Test
    void aRoleOverrideSatisfiesAUserTaskTheBpmnGivesNoGroups() {
        PackageDescriptor descriptor = orphanRoleFixture();

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(Set.of(), List.of(),
                        List.of(new com.ethiopiaone.integration.customwf.domain.model.WfTaskRoleOverride(
                                1L, 1L, "UserTask_NoRole", "RECEPTIONIST", null, null)),
                        List.of(),
                            Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.TASK_WITHOUT_ROLE))
                .isEmpty();
    }

    // ------------------------------------------------------------------ ERROR 4

    @Test
    void aServiceTaskTopicNoHandlerSupportsIsAnError() {
        PackageDescriptor descriptor = unknownTopicFixture();

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(Set.of(), List.of(), List.of(), List.of(), Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.TOPIC_WITHOUT_HANDLER))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.subject()).isEqualTo(FEEDBACK_TOPIC);
                    assertThat(f.message())
                            .contains(FEEDBACK_TOPIC)
                            .contains("Task_NotifyApplicant")
                            .contains("CustomServiceTaskHandler");
                });
    }

    @Test
    void aServiceTaskWithNoTopicAtAllIsAnError() {
        // The passport model's businessRuleTask defaults to decision-eval, so a
        // bare serviceTask with no taskDefinition is the topic-less shape.
        PackageDescriptor descriptor = PARSER.parse("no-topic.bpmn", topiclessBpmn(), List.of());

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(Set.of(), List.of(), List.of(), List.of(), Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.SERVICE_TASK_WITHOUT_TOPIC))
                .singleElement()
                .satisfies(f -> assertThat(f.subject()).isEqualTo("Task_NoTopic"));
    }

    // ------------------------------------------------------------------ ERROR 5

    @Test
    void aFormFieldBindingNamingAKeyNoFormDeclaresIsAnError() {
        List<WfDmnInputBinding> bindings = List.of(
                binding("applicationType", WfDmnInputBindingSource.FORM_FIELD, "applicationType", null, null),
                binding("reason", WfDmnInputBindingSource.FORM_FIELD, "reason", null, null),
                binding("processingOption", WfDmnInputBindingSource.FORM_FIELD, "noSuchField", null, null));

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(passport(), new PackageValidationInputs(
                        Set.of(DECISION), bindings, List.of(),
                        formWithKeys("applicationType", "reason", "processingOption"),
                            Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.FORM_FIELD_NOT_IN_TARGET_FORM))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.subject()).isEqualTo("Decision_ServiceFee#processingOption");
                    assertThat(f.message()).contains("noSuchField").contains("processingOption");
                });
    }

    @Test
    void formFieldBindingsAreNotCheckedWhenThePackageReachesNoForm() {
        // No service is routed to the package, so there is no target form set and
        // the key cannot be said to be wrong. Reporting it would make every
        // pre-catalog package permanently unpublishable.
        List<WfDmnInputBinding> bindings = List.of(
                binding("applicationType", WfDmnInputBindingSource.FORM_FIELD, "anything", null, null),
                binding("reason", WfDmnInputBindingSource.FORM_FIELD, "anything", null, null),
                binding("processingOption", WfDmnInputBindingSource.FORM_FIELD, "anything", null, null));

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(passport(), new PackageValidationInputs(Set.of(DECISION), bindings, List.of(), List.of(), Set.of()));

        assertThat(report.errors()).isEmpty();
    }

    // --------------------------------------------------------------- determinism

    @Test
    void theSameInputsAlwaysProduceTheSameReport() {
        PackageValidator validator = new PackageValidator(productionHandlers());
        PackageDescriptor descriptor = passport();
        PackageValidationInputs inputs = new PackageValidationInputs(
                Set.of(DECISION), List.of(), List.of(), List.of(),
                    Set.of());

        assertThat(validator.validate(descriptor, inputs))
                .isEqualTo(validator.validate(descriptor, inputs));
    }

    // ------------------------------------------------------------------ ERROR 6

    @Test
    void aUserTaskFormKeyNothingCanResolveIsAnErrorNamingThatKey() {
        PackageDescriptor descriptor = formKeyFixture();

        // One published form exists somewhere, but it carries a different key, so
        // the reference the task makes is still unresolvable.
        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(), List.of(), List.of(), List.of(),
                        Set.of("ANOTHER_SERVICE_INTAKE")));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.FORM_KEY_UNRESOLVED))
                .singleElement()
                .satisfies(f -> {
                    // The parser upper-cases what it reads, so the subject is the
                    // key as the runtime lookup would receive it.
                    assertThat(f.subject()).isEqualTo("PASSPORT_INTAKE");
                    assertThat(f.message())
                            .contains("UserTask_WithFormKey")
                            .contains("GET /api/v1/forms/by-key/PASSPORT_INTAKE");
                });
    }

    @Test
    void aUserTaskFormKeySomeReachableFormCarriesIsAccepted() {
        PackageDescriptor descriptor = formKeyFixture();

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(), List.of(), List.of(), List.of(),
                        Set.of("PASSPORT_INTAKE")));

        assertThat(report.errors())
                .noneMatch(f -> f.code().equals(PackageValidator.FORM_KEY_UNRESOLVED));
    }

    @Test
    void formKeysAreNotJudgedWhileNothingReachesThePackageWithOne() {
        PackageDescriptor descriptor = formKeyFixture();

        // No form anywhere carries a key, so no reference is judgeable - the
        // same rule check 5 applies. The task binding nothing stays legal.
        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(), List.of(), List.of(), List.of(),
                        Set.of()));

        assertThat(report.errors()).isEmpty();
    }

    // ------------------------------------------------------------------ ERROR 7

    @Test
    void aDecisionThatCanRejectButTheProcessBranchesOnlyOnApprovalIsAnError() {
        PackageDescriptor descriptor = eligibilityFixture("=result = \"approved\"");

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(DECISION_ELIGIBILITY), List.of(), List.of(), List.of(), Set.of()));

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DECISION_OUTCOME_UNREACHABLE))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.subject()).isEqualTo(DECISION_ELIGIBILITY);
                    assertThat(f.message())
                            .contains(DECISION_ELIGIBILITY)
                            .contains("Task_Eligibility")
                            .contains("rejection");
                });
    }

    @Test
    void aProcessThatBranchesOnBothDecisionOutcomesIsAccepted() {
        PackageDescriptor descriptor = eligibilityFixture(
                "=result = \"approved\"", "=result = \"rejected\"");

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(DECISION_ELIGIBILITY), List.of(), List.of(), List.of(), Set.of()));

        assertThat(report.errors())
                .noneMatch(f -> f.code().equals(PackageValidator.DECISION_OUTCOME_UNREACHABLE));
    }

    @Test
    void aDecisionThatOnlyEverApprovesNeedsNoRejectionBranch() {
        // The table can only say "approved", so a process that only branches on
        // approval is not missing anything: check 7 only fires on a decision that
        // declares both vocabularies.
        PackageDescriptor descriptor = eligibleOnlyDecisionFixture();

        ValidationReport report = new PackageValidator(productionHandlers())
                .validate(descriptor, new PackageValidationInputs(
                        Set.of(DECISION_ELIGIBILITY), List.of(), List.of(), List.of(), Set.of()));

        assertThat(report.errors())
                .noneMatch(f -> f.code().equals(PackageValidator.DECISION_OUTCOME_UNREACHABLE));
    }

    // ----------------------------------------------------------------- fixtures

    private static PackageDescriptor passport() {
        return PARSER.parse(PASSPORT_BPMN, passportBpmn, List.of(serviceFeeDmn));
    }

    /**
     * The real Passport decision called from a hand-built process in which an
     * earlier service task publishes {@code processingOption}. Parsed rather than
     * hand-assembled so check 1 still reads a real descriptor.
     */
    private static PackageDescriptor producerFixture() {
        return PARSER.parse("producer.bpmn", """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                                  id="Defs_Producer" targetNamespace="http://bpmn.io/schema/bpmn">
                  <bpmn:process id="producer" isExecutable="true">
                    <bpmn:startEvent id="Start" />
                    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start" targetRef="Task_ProduceOption" />
                    <bpmn:serviceTask id="Task_ProduceOption" name="Collect Processing Option">
                      <bpmn:extensionElements>
                        <zeebe:taskDefinition type="send-application-email" />
                        <zeebe:taskHeaders>
                          <zeebe:header key="resultVariable" value="processingOption" />
                        </zeebe:taskHeaders>
                      </bpmn:extensionElements>
                    </bpmn:serviceTask>
                    <bpmn:sequenceFlow id="Flow_2" sourceRef="Task_ProduceOption" targetRef="Decision_1" />
                    <bpmn:businessRuleTask id="Decision_1" name="Calculate Fee">
                      <bpmn:extensionElements>
                        <zeebe:calledDecision decisionId="%s" resultVariable="serviceFee" />
                      </bpmn:extensionElements>
                    </bpmn:businessRuleTask>
                  </bpmn:process>
                </bpmn:definitions>
                """.formatted(DECISION), List.of(serviceFeeDmn));
    }

    /** A user task whose {@code <ethio:userTask>} carries no candidateGroups. */
    private static PackageDescriptor orphanRoleFixture() {
        return PARSER.parse("orphan-role.bpmn", """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  xmlns:ethio="https://ethiopiaone.io/schema/1.0/bpmn"
                                  id="Defs_OrphanRole" targetNamespace="http://bpmn.io/schema/bpmn">
                  <bpmn:process id="orphan-role" isExecutable="true">
                    <bpmn:startEvent id="Start" />
                    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start" targetRef="UserTask_NoRole" />
                    <bpmn:userTask id="UserTask_NoRole" name="Unclaimed Review">
                      <bpmn:extensionElements>
                        <ethio:userTask />
                      </bpmn:extensionElements>
                    </bpmn:userTask>
                  </bpmn:process>
                </bpmn:definitions>
                """, List.of());
    }

    /** A service task on a topic nothing in the registry answers to. */
    private static PackageDescriptor unknownTopicFixture() {
        return PARSER.parse("unknown-topic.bpmn", """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                                  id="Defs_UnknownTopic" targetNamespace="http://bpmn.io/schema/bpmn">
                  <bpmn:process id="unknown-topic" isExecutable="true">
                    <bpmn:startEvent id="Start" />
                    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start" targetRef="Task_NotifyApplicant" />
                    <bpmn:serviceTask id="Task_NotifyApplicant" name="Notify Applicant">
                      <bpmn:extensionElements>
                        <zeebe:taskDefinition type="%s" />
                      </bpmn:extensionElements>
                    </bpmn:serviceTask>
                  </bpmn:process>
                </bpmn:definitions>
                """.formatted(FEEDBACK_TOPIC), List.of());
    }

    /** A service task with no taskDefinition at all, so the topic stays null. */
    private static String topiclessBpmn() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  id="Defs_NoTopic" targetNamespace="http://bpmn.io/schema/bpmn">
                  <bpmn:process id="no-topic" isExecutable="true">
                    <bpmn:startEvent id="Start" />
                    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start" targetRef="Task_NoTopic" />
                    <bpmn:serviceTask id="Task_NoTopic" name="Nameless Job" />
                  </bpmn:process>
                </bpmn:definitions>
                """;
    }

    /**
     * A user task binding its form by key ({@code passport_intake}, upper-cased
     * by the parser) with a candidate group, so the only check that can fire on
     * it is the formKey one.
     */
    private static PackageDescriptor formKeyFixture() {
        return PARSER.parse("form-key.bpmn", """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  xmlns:ethio="https://ethiopiaone.io/schema/1.0/bpmn"
                                  id="Defs_FormKey" targetNamespace="http://bpmn.io/schema/bpmn">
                  <bpmn:process id="form-key" isExecutable="true">
                    <bpmn:startEvent id="Start" />
                    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start" targetRef="UserTask_WithFormKey" />
                    <bpmn:userTask id="UserTask_WithFormKey" name="Intake">
                      <bpmn:extensionElements>
                        <ethio:userTask candidateGroups="RECEPTIONIST" />
                        <ethio:formDefinition formKey="passport_intake" />
                      </bpmn:extensionElements>
                    </bpmn:userTask>
                  </bpmn:process>
                </bpmn:definitions>
                """, List.of());
    }

    /**
     * A process whose only branch out of the decision's gateway is the given
     * condition(s), against a decision that can answer both {@code "approved"}
     * and {@code "rejected"} — the shape check 7 exists to catch.
     */
    private static PackageDescriptor eligibilityFixture(String... approvedAndRejectedConditions) {
        return PARSER.parse("eligibility.bpmn",
                eligibilityBpmn(approvedAndRejectedConditions), List.of(eligibilityDmn(true)));
    }

    /** The same process, but against a decision table that can only approve. */
    private static PackageDescriptor eligibleOnlyDecisionFixture() {
        return PARSER.parse("eligibility.bpmn",
                eligibilityBpmn("=result = \"approved\""), List.of(eligibilityDmn(false)));
    }

    private static String eligibilityBpmn(String... conditionExpressions) {
        StringBuilder gatewayFlows = new StringBuilder();
        for (int i = 0; i < conditionExpressions.length; i++) {
            gatewayFlows.append("""
                        <bpmn:sequenceFlow id="Flow_Branch_%d" name="branch-%d" sourceRef="Gateway"
                                           targetRef="End">
                          <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">%s</bpmn:conditionExpression>
                        </bpmn:sequenceFlow>
                    """.formatted(i, i, conditionExpressions[i]));
        }
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                                  xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                                  id="Defs_Eligibility" targetNamespace="http://bpmn.io/schema/bpmn">
                  <bpmn:process id="eligibility" isExecutable="true">
                    <bpmn:startEvent id="Start" />
                    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start" targetRef="Task_Eligibility" />
                    <bpmn:businessRuleTask id="Task_Eligibility" name="Check Eligibility">
                      <bpmn:extensionElements>
                        <zeebe:calledDecision decisionId="%s" resultVariable="result" />
                      </bpmn:extensionElements>
                    </bpmn:businessRuleTask>
                    <bpmn:sequenceFlow id="Flow_2" sourceRef="Task_Eligibility" targetRef="Gateway" />
                    <bpmn:exclusiveGateway id="Gateway" />
                %s    <bpmn:endEvent id="End" />
                  </bpmn:process>
                </bpmn:definitions>
                """.formatted(DECISION_ELIGIBILITY, gatewayFlows);
    }

    /**
     * A decision table returning {@code "approved"}, and — when {@code withRejection}
     * — a second rule returning {@code "rejected"}. The rules key off the input so
     * the two outcomes live in separate rules rather than one don't-care row.
     */
    private static String eligibilityDmn(boolean withRejection) {
        String rejectionRule = withRejection ? """
                      <rule id="Rule_Rejected">
                        <inputEntry id="In_Rejected"><text>"RENEWAL"</text></inputEntry>
                        <outputEntry id="Out_Rejected"><text>"rejected"</text></outputEntry>
                      </rule>
                """ : "";
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="https://www.omg.org/spec/DMN/20191111/MODEL/"
                             id="Defs_Eligibility" name="Eligibility"
                             namespace="http://example/dmn/eligibility">
                  <inputData id="InputData_ApplicationType" name="Application Type">
                    <variable id="Var_ApplicationType" name="applicationType" typeRef="string"/>
                  </inputData>
                  <decision id="%s" name="Determine Eligibility">
                    <variable id="Var_Result" name="result" typeRef="string"/>
                    <informationRequirement id="InfoReq_AppType">
                      <requiredInput href="#InputData_ApplicationType"/>
                    </informationRequirement>
                    <decisionTable id="DecisionTable_Eligibility" hitPolicy="UNIQUE">
                      <input id="Input_ApplicationType" label="Application Type">
                        <inputExpression id="InputExpr_AppType" typeRef="string">
                          <text>applicationType</text>
                        </inputExpression>
                      </input>
                      <output id="Output_Result" label="Result" name="result" typeRef="string"/>
                      <rule id="Rule_Approved">
                        <inputEntry id="In_Approved"><text>"NEW PASSPORT"</text></inputEntry>
                        <outputEntry id="Out_Approved"><text>"approved"</text></outputEntry>
                      </rule>
                %s    </decisionTable>
                  </decision>
                </definitions>
                """.formatted(DECISION_ELIGIBILITY, rejectionRule);
    }

    /**
     * The real handler beans the dispatcher runs on, so "the topic is registered"
     * means what it means in production rather than "a stub said so". The email
     * handler's two collaborators are never touched by {@code supports()}, which
     * is the only method the validator calls.
     */
    private static List<CustomServiceTaskHandler> productionHandlers() {
        return List.of(
                new CustomDecisionEvalHandler(
                        new CustomWfDmnService(InMemoryPackagePorts.dmns(), new DmnXmlParser()),
                        new DmnDecisionEvaluator(new FeelScalaEvaluator()),
                        org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository.class),
                        org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository.class)),
                new CustomSendApplicationEmailHandler(null, null),
                new CustomSimulationServiceTaskHandler());
    }

    private static List<WfDmnInputBinding> allThreeInputsBound() {
        return List.of(
                binding("applicationType", WfDmnInputBindingSource.DERIVED, null, "applicationTypeVar", Map.of()),
                binding("reason", WfDmnInputBindingSource.DERIVED, null, "reasonVar", Map.of()),
                binding("processingOption", WfDmnInputBindingSource.DERIVED, null, "processingOptionVar", Map.of()));
    }

    private static WfDmnInputBinding binding(String input, WfDmnInputBindingSource source,
                                             String formFieldKey, String derivedFrom, Map<String, Object> derivedMap) {
        return new WfDmnInputBinding(null, 1L, DECISION, input, source,
                formFieldKey, derivedFrom, derivedMap, null);
    }

    /** A form whose {@code fields} is a forms-js schema: field keys live under {@code properties}. */
    private static List<FormDefinition> formWithKeys(String... keys) {
        Map<String, Object> properties = new java.util.LinkedHashMap<>();
        for (String key : keys) {
            properties.put(key, Map.of("label", key, "type", "string"));
        }
        return List.of(new FormDefinition(7L, UUID.nameUUIDFromBytes("passport".getBytes(StandardCharsets.UTF_8)),
                "NEW", null, 1, "Passport", Map.of("type", "object", "properties", properties),
                null,
                com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus.PUBLISHED, null, null));
    }

    private static String resource(String name) {
        try (InputStream in = PackageValidatorTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as("classpath resource " + name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + name, e);
        }
    }
}
