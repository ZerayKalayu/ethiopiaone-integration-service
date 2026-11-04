package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WorkflowWebMapperTest {

    @Test
    void taskDetailResponseIncludesFormSchemaAndReadOnlyContext() {
        FormDefinitionRepository forms = mock(FormDefinitionRepository.class);
        when(forms.findPublishedForKey("REVIEW_FORM")).thenReturn(Optional.of(
                new FormDefinition(1L, null, null, "REVIEW_FORM", 1, "Review",
                        Map.of("type", "object", "properties", Map.of(
                                "docValid", Map.of("type", "boolean"),
                                "rejectionReason", Map.of("type", "string")),
                                "required", java.util.List.of("docValid")),
                        Map.of(), com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus.PUBLISHED, null, null)));

        CustomWfInstanceRepository instances = mock(CustomWfInstanceRepository.class);
        when(instances.findById(7L)).thenReturn(Optional.of(
                new com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance(
                        7L, "ik-7", 1L, "def", 1, "APP-1001",
                        com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus.ACTIVE,
                        Map.of("applicationNumber", "APP-1001", "serviceType", "passport",
                                "filePicker", "/uploads/x.pdf", "docValid", false),
                        java.time.LocalDateTime.now(), null, null, null, null)));

        CitizenApplicationRepository apps = mock(CitizenApplicationRepository.class);
        when(apps.findByApplicationNumber("APP-1001")).thenReturn(Optional.of(
                CitizenApplication.builder()
                        .id(UUID.randomUUID())
                        .applicationNumber("APP-1001")
                        .serviceType("passport")
                        .applicantInfo(new com.ethiopiaone.integration.domain.model.ApplicantInfo(
                                "Abebe Bekele", null, null, null, null, null, null, null,
                                null, null, null, null, null, null, null, null, null, null))
                        .build()));

        WorkflowWebMapper mapper = new WorkflowWebMapper(forms, instances, apps);

        WorkflowTask task = WorkflowTask.builder()
                .id(UUID.randomUUID())
                .userTaskKey(42L)
                .elementId("UserTask_1")
                .taskName("Review documents")
                .businessKey("APP-1001")
                .assignee("reviewer")
                .requiredRole("REVIEWER")
                .formKey("REVIEW_FORM")
                .processInstanceKey(7L)
                .state(WorkflowTaskState.ASSIGNED)
                .createdAt(LocalDateTime.now())
                .build();

        WorkflowTaskResponse resp = mapper.toTaskDetailResponse(task);

        assertThat(resp.taskName()).isEqualTo("Review documents");
        assertThat(resp.requiredRole()).isEqualTo("REVIEWER");
        // Linked form schema.
        @SuppressWarnings("unchecked")
        Map<String, Object> schema = (Map<String, Object>) resp.formSchema();
        assertThat(schema).isNotEmpty();
        assertThat(schema.get("required")).isEqualTo(java.util.List.of("docValid"));
        // Read-only context: process variables + applicant fullName.
        @SuppressWarnings("unchecked")
        Map<String, Object> context = (Map<String, Object>) resp.context();
        assertThat(context.get("applicationNumber")).isEqualTo("APP-1001");
        assertThat(context.get("serviceType")).isEqualTo("passport");
        assertThat(context.get("filePicker")).isEqualTo("/uploads/x.pdf");
        assertThat(context.get("docValid")).isEqualTo(false);
        assertThat(context.get("fullName")).isEqualTo("Abebe Bekele");
    }

    @Test
    void taskDetailResponseWithoutFormHasEmptySchemaAndContext() {
        FormDefinitionRepository forms = mock(FormDefinitionRepository.class);
        CustomWfInstanceRepository instances = mock(CustomWfInstanceRepository.class);
        CitizenApplicationRepository apps = mock(CitizenApplicationRepository.class);
        WorkflowWebMapper mapper = new WorkflowWebMapper(forms, instances, apps);

        WorkflowTask task = WorkflowTask.builder()
                .id(UUID.randomUUID())
                .userTaskKey(7L)
                .elementId("UserTask_2")
                .taskName("Plain task")
                .businessKey(null)
                .assignee("officer")
                .requiredRole(null)
                .formKey(null)
                .processInstanceKey(null)
                .state(WorkflowTaskState.CREATED)
                .createdAt(LocalDateTime.now())
                .build();

        WorkflowTaskResponse resp = mapper.toTaskDetailResponse(task);

        assertThat(resp.formSchema()).isEmpty();
        assertThat(resp.context()).isEmpty();
    }
}
