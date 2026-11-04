package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowTaskRepository;
import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfTaskHistoryService;
import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.infrastructure.email.TaskNotificationService;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins the engine-agnostic domain bridge wired into the legacy task façade's
 * custom-engine write paths. Before that fix, completing a custom task through
 * {@code /workflows/**} moved the engine token but left the citizen application
 * status (and any correction/rejection note) stale, because the custom branch
 * returned without the {@code advanceAfterCompletion} call that the legacy
 * branch used to perform.
 */
@ExtendWith(MockitoExtension.class)
class WorkflowTaskServiceCustomBridgeTest {

    @Mock private WorkflowTaskRepository taskRepository;
    @Mock private WorkflowInstanceRepository instanceRepository;
    @Mock private CitizenApplicationRepository citizenApplicationRepository;
    @Mock private CitizenApplicationService citizenApplicationService;
    @Mock private CitizenWorkflowOrchestrationService orchestrationService;
    @Mock private WorkflowTransitionService transitionService;
    @Mock private WorkflowProperties workflowProperties;
    @Mock private WorkflowWebMapper webMapper;
    @Mock private TaskNoteService taskNoteService;
    @Mock private TaskNotificationService taskNotificationService;
    @Mock private CustomWfTaskRepository customTaskRepository;
    @Mock private CustomWfInstanceRepository customInstanceRepository;
    @Mock private CustomWorkflowEngineService customEngine;
    @Mock private CustomWorkflowDomainAdvancementService customAdvancement;
    @Mock private CustomWfTaskHistoryService customWfTaskHistoryService;

    @InjectMocks private WorkflowTaskService service;

    private static CustomWfTask task(Long id, long instanceId, String elementId,
                                     String candidateGroups, String assignee) {
        return new CustomWfTask(id, instanceId, 99L, elementId, "Review", candidateGroups,
                null, null, assignee, CustomWfTaskState.ASSIGNED, 50,
                LocalDateTime.now(), null, null);
    }

    private static CustomWfInstance instance(long id, String businessKey) {
        return new CustomWfInstance(id, "ik-" + id, 1L, "passport-new", 1, businessKey,
                CustomWfInstanceStatus.ACTIVE, Map.of(), LocalDateTime.now(),
                null, null, null, null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void completeTaskByElementIdCustomBranchRunsDomainBridgeWithOfficerNotes() {
        String app = "APP-1001";
        CustomWfTask open = task(555L, 7L, "UserTask_1", "REVIEWER", "officer1");
        when(instanceRepository.findByBusinessKey(app)).thenReturn(Optional.empty());
        when(customTaskRepository.findOpen()).thenReturn(List.of(open));
        when(customInstanceRepository.findById(7L)).thenReturn(Optional.of(instance(7L, app)));
        when(customTaskRepository.findById(555L)).thenReturn(Optional.of(open));
        when(workflowProperties.canUserActOnTask(eq("officer1"), anyCollection())).thenReturn(true);

        service.completeTaskByElementId(app, "UserTask_1", Map.of("docValid", false),
                "officer1", "please fix", "RETURN_FOR_CORRECTION", "missing ID");

        ArgumentCaptor<Map<String, Object>> bridgeVars = ArgumentCaptor.forClass(Map.class);
        verify(customAdvancement).advanceAfterCompletion(
                eq(app), eq("UserTask_1"), eq("REVIEWER"), eq("officer1"), bridgeVars.capture());
        assertThat(bridgeVars.getValue())
                .containsEntry("docValid", false)
                .containsEntry("comment", "please fix")
                .containsEntry("correctionReason", "missing ID");
    }

    @Test
    void completeTaskCustomBranchRunsDomainBridge() {
        String app = "APP-2002";
        CustomWfTask open = task(777L, 8L, "UserTask_2", "SUPERVISOR", "boss");
        when(taskRepository.findByUserTaskKey(777L)).thenReturn(Optional.empty());
        when(customTaskRepository.findById(777L)).thenReturn(Optional.of(open));
        when(customInstanceRepository.findById(8L)).thenReturn(Optional.of(instance(8L, app)));
        when(workflowProperties.canUserActOnTask(eq("boss"), anyCollection())).thenReturn(true);
        when(workflowProperties.isSuperAdmin(eq("boss"))).thenReturn(true);

        service.completeTask(777L, Map.of("approved", true), "boss", "boss");

        verify(customAdvancement).advanceAfterCompletion(
                eq(app), eq("UserTask_2"), eq("SUPERVISOR"), eq("boss"), eq(Map.of("approved", true)));
    }

    @Test
    void completeTaskCustomBranchSkipsBridgeWhenApplicationUnknown() {
        CustomWfTask open = task(888L, 9L, "UserTask_3", "REVIEWER", null);
        when(taskRepository.findByUserTaskKey(888L)).thenReturn(Optional.empty());
        when(customTaskRepository.findById(888L)).thenReturn(Optional.of(open));
        when(customInstanceRepository.findById(9L)).thenReturn(Optional.empty());
        when(workflowProperties.isSuperAdmin(eq("admin"))).thenReturn(true);

        service.completeTask(888L, Map.of(), null, "admin");

        verify(customAdvancement, never()).advanceAfterCompletion(any(), any(), any(), any(), any());
    }
}
