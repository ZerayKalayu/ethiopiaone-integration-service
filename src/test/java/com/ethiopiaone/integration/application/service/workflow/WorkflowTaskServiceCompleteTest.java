package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowTaskRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfTaskHistoryService;
import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowDomainAdvancementService;
import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.domain.exception.FormValidationException;
import com.ethiopiaone.integration.domain.exception.InsufficientWorkflowRoleException;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkflowTaskServiceCompleteTest {

    @Mock private WorkflowTaskRepository taskRepository;
    @Mock private WorkflowInstanceRepository instanceRepository;
    @Mock private CitizenApplicationRepository citizenApplicationRepository;
    @Mock private CustomWfTaskRepository customTaskRepository;
    @Mock private CustomWfInstanceRepository customInstanceRepository;
    @Mock private CustomWorkflowEngineService customEngine;
    @Mock private WorkflowProperties workflowProperties;
    @Mock private FormSchemaService formSchemaService;
    @Mock private CustomWfTaskHistoryService customWfTaskHistoryService;
    @Mock private CustomWorkflowDomainAdvancementService customAdvancement;
    @Mock private WorkflowWebMapper webMapper;

    @InjectMocks private WorkflowTaskService service;

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 4, 7, 0);

    private static CustomWfTask openTask(long id, String formKey, String candidateGroups, String assignee) {
        return new CustomWfTask(id, 7L, 9L, "UserTask_1", "Review", candidateGroups, null, formKey, assignee,
                CustomWfTaskState.ASSIGNED, 50, NOW, null, null);
    }

    private static CustomWfTask completedTask(long id, String formKey) {
        return new CustomWfTask(id, 7L, 9L, "UserTask_1", "Review", null, null, formKey, "reviewer",
                CustomWfTaskState.COMPLETED, 50, NOW, NOW, NOW);
    }

    private static CustomWfInstance instance(String businessKey) {
        return new CustomWfInstance(7L, "ik-7", 1L, "def", 1, businessKey,
                CustomWfInstanceStatus.ACTIVE, Map.of(), NOW, null, null, null, null);
    }

    @Test
    void completeTaskAlreadyCompletedReturns409() {
        when(taskRepository.findByUserTaskKey(100L)).thenReturn(Optional.empty());
        when(customTaskRepository.findById(100L)).thenReturn(Optional.of(completedTask(100L, "FORM")));

        assertThatThrownBy(() -> service.completeTask(100L, Map.of(), "reviewer", "reviewer"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already completed");
    }

    @Test
    void completeTaskInsufficientRoleReturns403() {
        when(taskRepository.findByUserTaskKey(100L)).thenReturn(Optional.empty());
        when(customTaskRepository.findById(100L)).thenReturn(Optional.of(openTask(100L, "FORM", "REVIEWER", "reviewer")));
        when(customInstanceRepository.findById(7L)).thenReturn(Optional.of(instance("APP-1")));
        when(workflowProperties.canUserActOnTask(eq("reviewer"), anyCollection())).thenReturn(false);

        assertThatThrownBy(() -> service.completeTask(100L, Map.of(), "reviewer", "reviewer"))
                .isInstanceOf(InsufficientWorkflowRoleException.class);
    }

    @Test
    void completeTaskFormDrivenStoresCoercedTopLevelVariablesAndHistory() {
        when(taskRepository.findByUserTaskKey(100L)).thenReturn(Optional.empty());
        CustomWfTask task = openTask(100L, "REVIEW_FORM", "REVIEWER", "reviewer");
        when(customTaskRepository.findById(100L)).thenReturn(Optional.of(task));
        when(customInstanceRepository.findById(7L)).thenReturn(Optional.of(instance("APP-1")));
        when(workflowProperties.canUserActOnTask(eq("reviewer"), anyCollection())).thenReturn(true);

        var schema = new com.ethiopiaone.integration.domain.model.form.FormSchema();
        when(formSchemaService.schemaForFormKey("REVIEW_FORM")).thenReturn(Optional.of(schema));
        var coerced = Map.of("docValid", true, "fullName", "Abebe Bekele");
        when(formSchemaService.validateTaskVariables(schema,
                Map.of("docValid", "true", "fullName", "Abebe Bekele")))
                .thenReturn(coerced);
        when(customEngine.completeTask(100L, coerced)).thenReturn(instance("APP-1"));

        service.completeTask(100L,
                Map.of("docValid", "true", "fullName", "Abebe Bekele"), "reviewer", "reviewer");

        // Coerced (typed) variables are passed to the engine as top-level process
        // variables; the original formData is never touched.
        ArgumentCaptor<Map<String, Object>> vars = ArgumentCaptor.forClass(Map.class);
        verify(customEngine).completeTask(eq(100L), vars.capture());
        assertThat(vars.getValue()).containsEntry("docValid", true).containsEntry("fullName", "Abebe Bekele");

        // Completion history records completedBy/completedAt/submitted values.
        verify(customWfTaskHistoryService).recordCompletion(eq(task), eq("APP-1"), eq("reviewer"), eq(coerced));
        verify(customAdvancement).advanceCustomDomain(any(), any(), any(), any(), any());
    }

    @Test
    void completeTaskFormDrivenInvalidReturnsFieldErrors() {
        when(taskRepository.findByUserTaskKey(100L)).thenReturn(Optional.empty());
        when(customTaskRepository.findById(100L)).thenReturn(Optional.of(openTask(100L, "REVIEW_FORM", "REVIEWER", "reviewer")));
        when(customInstanceRepository.findById(7L)).thenReturn(Optional.of(instance("APP-1")));
        when(workflowProperties.canUserActOnTask(eq("reviewer"), anyCollection())).thenReturn(true);
        when(formSchemaService.schemaForFormKey("REVIEW_FORM"))
                .thenReturn(Optional.of(new com.ethiopiaone.integration.domain.model.form.FormSchema()));
        when(formSchemaService.validateTaskVariables(any(), any()))
                .thenThrow(new FormValidationException(
                        java.util.List.of(new com.ethiopiaone.integration.domain.exception.FormFieldError("docValid", "must be a boolean"))));

        assertThatThrownBy(() -> service.completeTask(100L,
                Map.of("docValid", "maybe", "fullName", "Abebe"), "reviewer", "reviewer"))
                .isInstanceOf(FormValidationException.class);

        verify(customEngine, never()).completeTask(any(), any());
        verify(customWfTaskHistoryService, never()).recordCompletion(any(), any(), any(), any());
    }

    @Test
    void completeTaskRawPathRequiresAdminRole() {
        when(taskRepository.findByUserTaskKey(100L)).thenReturn(Optional.empty());
        when(customTaskRepository.findById(100L)).thenReturn(Optional.of(openTask(100L, null, "REVIEWER", "reviewer")));
        when(customInstanceRepository.findById(7L)).thenReturn(Optional.of(instance("APP-1")));
        when(workflowProperties.canUserActOnTask(eq("reviewer"), anyCollection())).thenReturn(true);
        when(workflowProperties.isSuperAdmin("reviewer")).thenReturn(false);

        assertThatThrownBy(() -> service.completeTask(100L, Map.of(), "reviewer", "reviewer"))
                .isInstanceOf(InsufficientWorkflowRoleException.class);

        verify(customEngine, never()).completeTask(any(), any());
    }

    @Test
    void completeTaskRawPathSucceedsForAdmin() {
        when(taskRepository.findByUserTaskKey(100L)).thenReturn(Optional.empty());
        when(customTaskRepository.findById(100L)).thenReturn(Optional.of(openTask(100L, null, "REVIEWER", "admin")));
        when(customInstanceRepository.findById(7L)).thenReturn(Optional.of(instance("APP-1")));
        when(workflowProperties.canUserActOnTask(eq("admin"), anyCollection())).thenReturn(true);
        when(workflowProperties.isSuperAdmin("admin")).thenReturn(true);
        when(customEngine.completeTask(100L, Map.of())).thenReturn(instance("APP-1"));

        service.completeTask(100L, Map.of(), null, "admin");

        verify(customEngine).completeTask(eq(100L), eq(Map.of()));
    }
}
