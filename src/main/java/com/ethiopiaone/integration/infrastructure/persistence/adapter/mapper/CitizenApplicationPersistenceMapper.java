package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

// infrastructure/persistence/adapter/CitizenApplicationPersistenceMapper.java

import com.ethiopiaone.integration.application.common.pagination.PageResult;
import com.ethiopiaone.integration.domain.model.ApplicantInfo;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UploadedDocumentRef;
import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenApplicationJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class CitizenApplicationPersistenceMapper {

    public CitizenApplicationJpaEntity toEntity(CitizenApplication domain) {
        ApplicantInfo a = domain.getApplicantInfo();

        // Core typed columns (directly queryable)
        // Extended fields go into applicantInfo JSONB map
        Map<String, Object> applicantInfoMap = Map.of(
                "fatherName",       nullSafe(a.fatherName()),
                "grandfatherName",  nullSafe(a.grandfatherName()),
                "dateOfBirth",      nullSafe(a.dateOfBirth()),
                "gender",           nullSafe(a.gender()),
                "nationality",      nullSafe(a.nationality()),
                "zone",             nullSafe(a.zone()),
                "woreda",           nullSafe(a.woreda()),
                "kebele",           nullSafe(a.kebele()),
                "houseNumber",      nullSafe(a.houseNumber())
        );

        List<Map<String, Object>> docs = (domain.getUploadedDocuments() == null ? List.<UploadedDocumentRef>of() : domain.getUploadedDocuments())
                .stream()
                .map(d -> Map.<String, Object>of(
                        "id",               d.id() != null ? d.id().toString() : java.util.UUID.randomUUID().toString(),
                        "originalFileName", d.originalFileName(),
                        "contentType",      d.contentType(),
                        "size",             d.size(),
                        "storageUrl",       d.storageUrl()
                ))
                .toList();

        return CitizenApplicationJpaEntity.builder()
                //.internalId(UUID.randomUUID())
                .id(domain.getId() != null
                ? domain.getId()
                : UUID.randomUUID()) // ✅ preserve existing ID
                .serviceId(domain.getServiceId())
                .serviceName(domain.getServiceName())
                .applicationId(domain.getApplicationId())
                .serviceCategory(domain.getServiceCategory())
                .serviceType(domain.getServiceType())
                .submittedBy(domain.getSubmittedBy())
                .fullName(a.fullName())
                .phoneNumber(a.phoneNumber())
                .email(a.email())
                .region(a.region())
                .applicantInfo(applicantInfoMap)
                .serviceFormData(domain.getServiceFormData())
                .uploadedDocuments(docs)
                .applicationNumber(domain.getApplicationNumber())
                .applicationStatus(domain.getApplicationStatus())
                .currentWorkflowStep(domain.getCurrentWorkflowStep())
                .currentWorkflowOutcome(domain.getCurrentWorkflowOutcome())
                .assignedAgency(domain.getAssignedAgency())
                .assignedRole(domain.getAssignedRole())
                .assignedOfficer(domain.getAssignedOfficer())
                .reviewComment(domain.getReviewComment())
                .correctionRequestedBy(domain.getCorrectionRequestedBy())
                .correctionRequestedAt(domain.getCorrectionRequestedAt())
                .correctionMessage(domain.getCorrectionMessage())
                .correctionCount(domain.getCorrectionCount() != null
                        ? domain.getCorrectionCount()
                        : 0)
                .submittedAt(domain.getSubmittedAt())
                .updatedAt(domain.getUpdatedAt())
                .workflowDefinitionId(domain.getWorkflowDefinitionId())
                .workflowInstanceId(domain.getWorkflowInstanceId())
                .currentWorkflowTaskId(domain.getCurrentWorkflowTaskId())
                .processDefinitionKey(domain.getProcessDefinitionKey())
                .processInstanceKey(domain.getProcessInstanceKey())
                .currentUserTaskKey(domain.getCurrentUserTaskKey())
                .bpmnProcessId(domain.getBpmnProcessId())
                .engineType(domain.getEngineType())
                .customInstanceKey(domain.getCustomInstanceKey())
                .formDefinitionId(domain.getFormDefinitionId())
                .formVersion(domain.getFormVersion())
                .build();
    }

    @SuppressWarnings("unchecked")
    public CitizenApplication toDomain(CitizenApplicationJpaEntity entity) {
        Map<String, Object> ai = entity.getApplicantInfo();

        ApplicantInfo applicantInfo = new ApplicantInfo(
                entity.getFullName(),
                (String) ai.get("fatherName"),
                (String) ai.get("grandfatherName"),
                (String) ai.get("dateOfBirth"),
                (String) ai.get("gender"),
                (String) ai.get("nationality"),
                entity.getPhoneNumber(),
                entity.getEmail(),
                entity.getRegion(),
                (String) ai.get("zone"),
                (String) ai.get("woreda"),
                (String) ai.get("kebele"),
                (String) ai.get("houseNumber")
        );

        List<UploadedDocumentRef> docs = (entity.getUploadedDocuments() == null ? List.<Map<String, Object>>of() : entity.getUploadedDocuments())
                .stream()
                .map(d -> new UploadedDocumentRef(
                        d.get("id") != null ? UUID.fromString((String) d.get("id")) : java.util.UUID.randomUUID(),
                        (String) d.get("originalFileName"),
                        (String) d.get("contentType"),
                        d.get("size") instanceof Number ? ((Number) d.get("size")).longValue() : 0L,
                        (String) d.get("storageUrl")
                ))
                .toList();

        return CitizenApplication.builder()
                .id(entity.getId()) // add this to avoid duplicate key value error
                .serviceId(entity.getServiceId())
                .serviceName(entity.getServiceName())
                .applicationId(entity.getApplicationId())
                .serviceCategory(entity.getServiceCategory())
                .serviceType(entity.getServiceType())
                .submittedBy(entity.getSubmittedBy())
                .applicantInfo(applicantInfo)
                .serviceFormData(entity.getServiceFormData())
                .uploadedDocuments(docs)
                .applicationNumber(entity.getApplicationNumber())
                .applicationStatus(entity.getApplicationStatus())
                .currentWorkflowStep(entity.getCurrentWorkflowStep())
                .currentWorkflowOutcome(entity.getCurrentWorkflowOutcome())
                .assignedAgency(entity.getAssignedAgency())
                .assignedRole(entity.getAssignedRole())
                .assignedOfficer(entity.getAssignedOfficer())
                .reviewComment(entity.getReviewComment())
                .correctionRequestedBy(entity.getCorrectionRequestedBy())
                .correctionRequestedAt(entity.getCorrectionRequestedAt())
                .correctionMessage(entity.getCorrectionMessage())
                .correctionCount(entity.getCorrectionCount())
                .submittedAt(entity.getSubmittedAt())
                .updatedAt(entity.getUpdatedAt())
                .workflowDefinitionId(entity.getWorkflowDefinitionId())
                .workflowInstanceId(entity.getWorkflowInstanceId())
                .currentWorkflowTaskId(entity.getCurrentWorkflowTaskId())
                .processDefinitionKey(entity.getProcessDefinitionKey())
                .processInstanceKey(entity.getProcessInstanceKey())
                .currentUserTaskKey(entity.getCurrentUserTaskKey())
                .bpmnProcessId(entity.getBpmnProcessId())
                .engineType(entity.getEngineType())
                .customInstanceKey(entity.getCustomInstanceKey())
                .formDefinitionId(entity.getFormDefinitionId())
                .formVersion(entity.getFormVersion())
                .build();
    }

    public PageResult<CitizenApplication> toPageResult(
            Page<CitizenApplicationJpaEntity> page) {

        return new PageResult<>(

                page.getContent()
                        .stream()
                        .map(this::toDomain)
                        .toList(),

                page.getNumber(),

                page.getSize(),

                page.getTotalElements(),

                page.getTotalPages(),

                page.isFirst(),

                page.isLast()
        );
    }

    private String nullSafe(String value) {
        return value != null ? value : "";
    }
}
