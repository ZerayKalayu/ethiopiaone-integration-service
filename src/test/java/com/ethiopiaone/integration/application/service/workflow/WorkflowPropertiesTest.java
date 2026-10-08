package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Role-based action fallback ({@link WorkflowProperties#resolveActionByRole})
 * and the shared variable-aware refinement it delegates to. Both the Camunda
 * path ({@code WorkflowTaskService}) and the custom-engine bridge
 * ({@code CustomWorkflowDomainAdvancementService}) rely on these semantics
 * when a completed task's element id is not in the {@code task-element-ids}
 * config (e.g. BPMN authored in the Atlas Workflow Modeler).
 */
class WorkflowPropertiesTest {

    private WorkflowProperties props;

    @BeforeEach
    void setUp() {
        props = new WorkflowProperties();
    }

    // ---------- config-mapped path (resolveAction) ----------

    @Test
    void resolveActionByElementIdAppliesVariableLogic() {
        props.setTaskElementIds(Map.of("Activity_1272mt7", "VERIFY_DOCUMENTS"));

        assertThat(props.resolveAction("Activity_1272mt7", Map.of("docValid", true)))
                .contains(WorkflowAction.SEND_TO_PAYMENT);
        assertThat(props.resolveAction("Activity_1272mt7", Map.of("docValid", false)))
                .contains(WorkflowAction.RETURN_FOR_CORRECTION);
        assertThat(props.resolveAction("Activity_1272mt7",
                Map.of("docValid", false, "rejectPermanently", true)))
                .contains(WorkflowAction.REJECT);
    }

    @Test
    void resolveActionIsEmptyForUnknownElementId() {
        props.setTaskElementIds(Map.of("Activity_1272mt7", "VERIFY_DOCUMENTS"));

        assertThat(props.resolveAction("UserTask_1", Map.of("docValid", true))).isEmpty();
    }

    @Test
    void resolveActionIsEmptyWhenConfiguredNameIsNotAnEnum() {
        props.setTaskElementIds(Map.of("UserTask_X", "NOT_A_WORKFLOW_ACTION"));

        assertThat(props.resolveAction("UserTask_X", Map.of())).isEmpty();
    }

    // ---------- role fallback (resolveActionByRole) ----------

    @Test
    void infersBaseActionFromEachKnownCandidateGroup() {
        assertThat(props.resolveActionByRole("RECEPTIONIST", Map.of()))
                .contains(WorkflowAction.MARK_RECEIVED);
        assertThat(props.resolveActionByRole("REVIEWER", Map.of()))
                .contains(WorkflowAction.VERIFY_DOCUMENTS);
        assertThat(props.resolveActionByRole("PAYMENT_OFFICER", Map.of()))
                .contains(WorkflowAction.PAYMENT_CONFIRMED);
        assertThat(props.resolveActionByRole("SUPERVISOR", Map.of()))
                .contains(WorkflowAction.APPROVE);
    }

    @Test
    void acceptsRoleAliasesAndIgnoresCaseAndWhitespace() {
        assertThat(props.resolveActionByRole(" payment ", Map.of()))
                .contains(WorkflowAction.PAYMENT_CONFIRMED);
        assertThat(props.resolveActionByRole("cashier", Map.of()))
                .contains(WorkflowAction.PAYMENT_CONFIRMED);
        assertThat(props.resolveActionByRole("approver", Map.of()))
                .contains(WorkflowAction.APPROVE);
    }

    @Test
    void roleFallbackDrivesCorrectionsFromCompletionVariables() {
        assertThat(props.resolveActionByRole("REVIEWER", Map.of("docValid", false)))
                .contains(WorkflowAction.RETURN_FOR_CORRECTION);
        assertThat(props.resolveActionByRole("REVIEWER",
                Map.of("docValid", false, "rejectPermanently", true)))
                .contains(WorkflowAction.REJECT);
        assertThat(props.resolveActionByRole("PAYMENT_OFFICER", Map.of("paymentValid", false)))
                .contains(WorkflowAction.RETURN_FOR_CORRECTION);
        assertThat(props.resolveActionByRole("SUPERVISOR", Map.of("approved", false)))
                .contains(WorkflowAction.RETURN_FOR_CORRECTION);
        assertThat(props.resolveActionByRole("SUPERVISOR", Map.of("approved", true)))
                .contains(WorkflowAction.APPROVE);
    }

    @Test
    void acceptsBooleanValuesEncodedAsStrings() {
        assertThat(props.resolveActionByRole("REVIEWER", Map.of("docValid", "false")))
                .contains(WorkflowAction.RETURN_FOR_CORRECTION);
    }

    @Test
    void walksTheCandidateGroupListInOrderAndSkipsUnknownGroups() {
        // first known group in the CSV wins
        assertThat(props.resolveActionByRole("CITIZEN, REVIEWER", Map.of()))
                .contains(WorkflowAction.VERIFY_DOCUMENTS);
        assertThat(props.resolveActionByRole("SOME_EXTERNAL_GROUP, SUPERVISOR", Map.of()))
                .contains(WorkflowAction.APPROVE);
    }

    @Test
    void returnsEmptyWhenNoCandidateGroupMapsToAnAction() {
        assertThat(props.resolveActionByRole("CITIZEN", Map.of())).isEmpty();
        assertThat(props.resolveActionByRole("CITIZEN, AUDITOR", Map.of("approved", true))).isEmpty();
    }

    @Test
    void returnsEmptyForMissingCandidateGroups() {
        assertThat(props.resolveActionByRole(null, Map.of())).isEmpty();
        assertThat(props.resolveActionByRole("", Map.of())).isEmpty();
        assertThat(props.resolveActionByRole("   ", Map.of())).isEmpty();
        assertThat(props.resolveActionByRole(",,", Map.of())).isEmpty();
    }

    // ---------- shared refinement ----------

    @Test
    void emptyVariablesFallThroughToTheBaseActionItself() {
        assertThat(props.resolveActionByRole("REVIEWER", null))
                .contains(WorkflowAction.VERIFY_DOCUMENTS);
        assertThat(props.resolveActionByRole("REVIEWER", Map.of()))
                .contains(WorkflowAction.VERIFY_DOCUMENTS);
    }

    @Test
    void stringTrueAndBooleanTrueAreEquallyAccepted() {
        props.setTaskElementIds(Map.of("Activity_0pay001", "PAYMENT_CONFIRMED"));

        assertThat(props.resolveAction("Activity_0pay001", Map.of("paymentValid", "true")))
                .contains(WorkflowAction.PAYMENT_CONFIRMED);
        assertThat(props.resolveAction("Activity_0pay001", Map.of("paymentValid", Boolean.TRUE)))
                .contains(WorkflowAction.PAYMENT_CONFIRMED);
    }

    @Test
    void missingGatewayVariableDefaultsToThePassingBranch() {
        props.setTaskElementIds(Map.of("Activity_0l9am06", "APPROVE"));

        // no `approved` key at all: the documented default is "valid"
        assertThat(props.resolveAction("Activity_0l9am06", Map.of("other", "x")))
                .contains(WorkflowAction.APPROVE);
    }

    @Test
    void bothPathsProduceIdenticalResultsForTheSameBaseActionAndVariables() {
        props.setTaskElementIds(Map.of("Activity_1272mt7", "VERIFY_DOCUMENTS"));

        Optional<WorkflowAction> byConfig = props.resolveAction(
                "Activity_1272mt7", Map.of("docValid", false));
        Optional<WorkflowAction> byRole = props.resolveActionByRole(
                "REVIEWER", Map.of("docValid", false));

        assertThat(byRole).isEqualTo(byConfig);
    }
}
