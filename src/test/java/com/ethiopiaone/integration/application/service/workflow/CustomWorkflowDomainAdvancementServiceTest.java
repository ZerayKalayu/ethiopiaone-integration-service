package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.infrastructure.email.TaskNotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins the terminal-outcome bridge added to
 * {@link CustomWorkflowDomainAdvancementService}. The custom engine only
 * records that an instance reached COMPLETED, not which end event fired, so the
 * approved/rejected outcome is read from the instance's final variables. Before
 * this, a DMN-driven process (trade licence, birth certificate) finished with
 * {@code decision=APPROVED} while the citizen application stayed stuck at
 * UNDER_REVIEW, because the bridge only inferred an action from the element id
 * or candidate group.
 */
@ExtendWith(MockitoExtension.class)
class CustomWorkflowDomainAdvancementServiceTest {

    @Mock private WorkflowProperties workflowProperties;
    @Mock private WorkflowTransitionService transitionService;
    @Mock private CitizenApplicationService citizenApplicationService;
    @Mock private CitizenApplicationRepository citizenApplicationRepository;
    @Mock private CustomWfInstanceRepository customWfInstanceRepository;
    @Mock private TaskNoteService taskNoteService;
    @Mock private TaskNotificationService taskNotificationService;

    @InjectMocks private CustomWorkflowDomainAdvancementService service;

    private static final String APP = "APP-2026-258248";
    private static final String INSTANCE_KEY = "ik-1";

    private static CitizenApplication application() {
        return CitizenApplication.builder()
                .id(UUID.randomUUID())
                .applicationNumber(APP)
                .customInstanceKey(INSTANCE_KEY)
                .applicationStatus(ApplicationStatus.UNDER_REVIEW)
                .currentWorkflowStep(WorkflowStep.DOCUMENT_VERIFICATION)
                .assignedAgency("AGENCY")
                .assignedRole("REVIEWER")
                .assignedOfficer("officer1")
                .build();
    }

    private static CustomWfInstance completedInstance(Map<String, Object> variables) {
        return new CustomWfInstance(
                1L, INSTANCE_KEY, 1L, "process-trade-license", 1, APP,
                CustomWfInstanceStatus.COMPLETED, variables, LocalDateTime.now(),
                LocalDateTime.now(), null, null, null);
    }

    private static CustomWfInstance activeInstance(Map<String, Object> variables) {
        return new CustomWfInstance(
                1L, INSTANCE_KEY, 1L, "process-trade-license", 1, APP,
                CustomWfInstanceStatus.ACTIVE, variables, LocalDateTime.now(),
                null, null, null, null);
    }

    @Test
    void approvedDecisionOnCompletedInstanceApprovesApplication() {
        CitizenApplication app = application();
        when(citizenApplicationRepository.findByApplicationNumber(APP)).thenReturn(Optional.of(app));
        when(customWfInstanceRepository.findByInstanceKey(INSTANCE_KEY))
                .thenReturn(Optional.of(completedInstance(Map.of("decision", "APPROVED"))));

        service.advanceAfterCompletion(APP, "UserTask_Review", "REVIEWER", "officer1", Map.of());

        verify(citizenApplicationService).changeStatus(
                eq(app.getId()),
                eq(ApplicationStatus.APPROVED),
                eq(WorkflowStep.ISSUANCE),
                eq(WorkflowOutcome.APPROVED),
                eq("officer1"),
                eq("AGENCY"),
                eq("REVIEWER"),
                eq("officer1"),
                anyString());
        verify(workflowProperties, never()).resolveActionByRole(anyString(), any());
    }

    @Test
    void rejectedDecisionOnCompletedInstanceRejectsApplication() {
        CitizenApplication app = application();
        when(citizenApplicationRepository.findByApplicationNumber(APP)).thenReturn(Optional.of(app));
        when(customWfInstanceRepository.findByInstanceKey(INSTANCE_KEY))
                .thenReturn(Optional.of(completedInstance(Map.of("decision", "REJECTED"))));

        service.advanceAfterCompletion(APP, "UserTask_Review", "REVIEWER", "officer1", Map.of());

        verify(citizenApplicationService).changeStatus(
                eq(app.getId()),
                eq(ApplicationStatus.REJECTED),
                eq(WorkflowStep.SUPERVISOR_REVIEW),
                eq(WorkflowOutcome.REJECTED),
                eq("officer1"),
                eq("AGENCY"),
                eq("REVIEWER"),
                eq("officer1"),
                anyString());
    }

    @Test
    void invalidDocumentsOnCompletedInstanceRejectsApplication() {
        CitizenApplication app = application();
        when(citizenApplicationRepository.findByApplicationNumber(APP)).thenReturn(Optional.of(app));
        when(customWfInstanceRepository.findByInstanceKey(INSTANCE_KEY))
                .thenReturn(Optional.of(completedInstance(Map.of("docValid", false))));

        service.advanceAfterCompletion(APP, "UserTask_2", "REVIEWER", "officer1", Map.of());

        verify(citizenApplicationService).changeStatus(
                eq(app.getId()),
                eq(ApplicationStatus.REJECTED),
                eq(WorkflowStep.SUPERVISOR_REVIEW),
                eq(WorkflowOutcome.REJECTED),
                eq("officer1"),
                eq("AGENCY"),
                eq("REVIEWER"),
                eq("officer1"),
                anyString());
    }

    @Test
    void activeInstanceFallsBackToElementRoleInference() {
        CitizenApplication app = application();
        when(citizenApplicationRepository.findByApplicationNumber(APP)).thenReturn(Optional.of(app));
        when(customWfInstanceRepository.findByInstanceKey(INSTANCE_KEY))
                .thenReturn(Optional.of(activeInstance(Map.of("docValid", true))));
        when(workflowProperties.resolveAction(eq("UserTask_1"), any())).thenReturn(Optional.empty());
        when(workflowProperties.resolveActionByRole(eq("RECEPTIONIST"), any())).thenReturn(Optional.empty());

        service.advanceAfterCompletion(APP, "UserTask_1", "RECEPTIONIST", "officer1", Map.of("docValid", true));

        // Not terminalised: a still-active instance must not be approved/rejected.
        verify(citizenApplicationService, never()).changeStatus(
                any(), any(), any(), any(), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void completedInstanceWithoutOutcomeKeysFallsBackToInference() {
        CitizenApplication app = application();
        when(citizenApplicationRepository.findByApplicationNumber(APP)).thenReturn(Optional.of(app));
        when(customWfInstanceRepository.findByInstanceKey(INSTANCE_KEY))
                .thenReturn(Optional.of(completedInstance(Map.of("serviceFee", 500))));
        when(workflowProperties.resolveAction(eq("UserTask_Review"), any())).thenReturn(Optional.empty());
        when(workflowProperties.resolveActionByRole(eq("REVIEWER"), any())).thenReturn(Optional.empty());

        service.advanceAfterCompletion(APP, "UserTask_Review", "REVIEWER", "officer1", Map.of());

        verify(citizenApplicationService, never()).changeStatus(
                any(), any(), any(), any(), anyString(), anyString(), anyString(), anyString(), anyString());
    }
}
