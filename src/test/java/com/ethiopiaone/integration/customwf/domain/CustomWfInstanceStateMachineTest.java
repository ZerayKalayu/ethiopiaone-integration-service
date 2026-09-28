package com.ethiopiaone.integration.customwf.domain;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the Operate-style process-instance state machine.
 */
class CustomWfInstanceStateMachineTest {

    @Test
    void terminalStatusesAreDetected() {
        assertThat(CustomWfInstanceStateMachine.isTerminal(CustomWfInstanceStatus.COMPLETED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.isTerminal(CustomWfInstanceStatus.TERMINATED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.isTerminal(CustomWfInstanceStatus.CANCELED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.isTerminal(CustomWfInstanceStatus.ACTIVE)).isFalse();
        assertThat(CustomWfInstanceStateMachine.isTerminal(CustomWfInstanceStatus.SUSPENDED)).isFalse();
        assertThat(CustomWfInstanceStateMachine.isTerminal(CustomWfInstanceStatus.INCIDENT)).isFalse();
    }

    @Test
    void creationLandsInActive() {
        assertThat(CustomWfInstanceStateMachine.canTransition(null, CustomWfInstanceStatus.ACTIVE)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(null, CustomWfInstanceStatus.COMPLETED)).isFalse();
    }

    @Test
    void activeCanReachAllNonTerminalToSuspendedIncidentAndTerminals() {
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.ACTIVE, CustomWfInstanceStatus.SUSPENDED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.ACTIVE, CustomWfInstanceStatus.INCIDENT)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.ACTIVE, CustomWfInstanceStatus.COMPLETED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.ACTIVE, CustomWfInstanceStatus.TERMINATED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.ACTIVE, CustomWfInstanceStatus.CANCELED)).isTrue();
    }

    @Test
    void suspendedCanResumeOrTerminateButNotCompleteDirectly() {
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.SUSPENDED, CustomWfInstanceStatus.ACTIVE)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.SUSPENDED, CustomWfInstanceStatus.TERMINATED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.SUSPENDED, CustomWfInstanceStatus.CANCELED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.SUSPENDED, CustomWfInstanceStatus.COMPLETED)).isFalse();
    }

    @Test
    void incidentCanResolveTerminateCancelOrSuspend() {
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.INCIDENT, CustomWfInstanceStatus.ACTIVE)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.INCIDENT, CustomWfInstanceStatus.TERMINATED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.INCIDENT, CustomWfInstanceStatus.CANCELED)).isTrue();
        assertThat(CustomWfInstanceStateMachine.canTransition(CustomWfInstanceStatus.INCIDENT, CustomWfInstanceStatus.SUSPENDED)).isTrue();
    }

    @Test
    void terminalStatesAcceptNoFurtherTransitions() {
        for (CustomWfInstanceStatus t : new CustomWfInstanceStatus[]{
                CustomWfInstanceStatus.COMPLETED,
                CustomWfInstanceStatus.TERMINATED,
                CustomWfInstanceStatus.CANCELED}) {
            for (CustomWfInstanceStatus to : CustomWfInstanceStatus.values()) {
                assertThat(CustomWfInstanceStateMachine.canTransition(t, to))
                        .as(t + " -> " + to).isFalse();
            }
        }
    }
}
