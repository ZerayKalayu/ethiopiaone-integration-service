// infrastructure/web/mapper/CitizenApplicationWebMapper.java
package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.domain.model.ApplicantInfo;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UploadedDocumentRef;
import com.ethiopiaone.integration.infrastructure.web.dto.citizenapp.*;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class CitizenApplicationWebMapper {

    public CitizenApplication toDomain(SubmitCitizenApplicationRequest dto) {
        ApplicantInfo applicantInfo = dto.applicantInfo() != null
                ? new ApplicantInfo(
                dto.applicantInfo().fullName(),
                dto.applicantInfo().fatherName(),
                dto.applicantInfo().grandfatherName(),
                dto.applicantInfo().dateOfBirth(),
                dto.applicantInfo().gender(),
                dto.applicantInfo().nationality(),
                dto.applicantInfo().phoneNumber(),
                dto.applicantInfo().email(),
                dto.applicantInfo().region(),
                dto.applicantInfo().zone(),
                dto.applicantInfo().woreda(),
                dto.applicantInfo().kebele(),
                dto.applicantInfo().houseNumber()
        )
                : null;

        List<UploadedDocumentRef> docs = dto.uploadedDocuments() != null
                ? dto.uploadedDocuments().stream()
                .map(d -> new UploadedDocumentRef(
                        d.id() != null ? d.id() : java.util.UUID.randomUUID(), d.originalFileName(),
                        d.contentType(), d.size(), d.storageUrl()))
                .toList()
                : List.of();

        return CitizenApplication.create(
                dto.serviceId(),
                dto.serviceName(),
                dto.applicationId(),
                dto.serviceCategory(),
                dto.serviceType(),
                applicantInfo,
                dto.serviceFormData(),
                docs
        );
    }

    public CitizenApplication toDomain(ApplicationRequest request) {
        // Convert serviceId string to UUID
        UUID serviceUuid = request.serviceId() != null ? UUID.fromString(request.serviceId()) : null;

        // Map applicant info
        ApplicantInfo applicantInfo = new ApplicantInfo(
                request.applicant().fullName(),
                request.applicant().fatherName(),
                request.applicant().grandfatherName(),
                request.applicant().dateOfBirth(),
                request.applicant().gender(),
                request.applicant().nationality(),
                request.applicant().phoneNumber(),
                request.applicant().email(),
                request.applicant().region(),
                request.applicant().zone(),
                request.applicant().woreda(),
                request.applicant().kebele(),
                request.applicant().houseNumber()
        );

        // Map documents
        List<UploadedDocumentRef> docs = request.documents().stream()
                .map(d -> new UploadedDocumentRef(
                        UUID.fromString(d.id()),          // convert String → UUID
                        d.originalFileName(),
                        d.contentType(),
                        0L,                               // size not in payload → default to 0
                        d.downloadUrl()                   // map to storageUrl
                ))
                .toList();


        // Build domain object using factory method
        return CitizenApplication.create(
                serviceUuid,
                request.serviceName(),
                request.applicationId(),
                request.serviceCategory(),
                null,
                applicantInfo,
                request.formData(),
                docs
        );
    }

    public ApplicationSubmittedResponse toSubmittedResponse(
            CitizenApplication domain) {
        return ApplicationSubmittedResponse.of(
                domain.getApplicationNumber(),
                domain.getApplicationStatus(),
                domain.getServiceName(),
                domain.getServiceCategory(),
                domain.getSubmittedAt()
        );
    }

    public ApplicationStatusResponse toStatusResponse(
            CitizenApplication domain) {
        return new ApplicationStatusResponse(
                domain.getApplicationNumber(),
                domain.getApplicationStatus(),
                domain.getUpdatedAt()
        );
    }

    public ApplicationDetailsResponse toDetailsResponse(
            CitizenApplication domain) {

        ApplicantInfo applicant = domain.getApplicantInfo();

        ApplicantInfoResponse applicantDto =
                new ApplicantInfoResponse(
                        applicant.fullName(),
                        applicant.fatherName(),
                        applicant.grandfatherName(),
                        applicant.dateOfBirth(),
                        applicant.gender(),
                        applicant.nationality(),
                        applicant.phoneNumber(),
                        applicant.email(),
                        applicant.region(),
                        applicant.zone(),
                        applicant.woreda(),
                        applicant.kebele(),
                        applicant.houseNumber()
                );

        List<DocumentResponse> documents =
                domain.getUploadedDocuments()
                        .stream()
                        .map(d -> new DocumentResponse(
                                d.id(),
                                d.originalFileName(),
                                d.contentType(),
                                d.size(),
                                d.storageUrl()
                        ))
                        .toList();

        return new ApplicationDetailsResponse(
                domain.getApplicationId(),

                domain.getApplicationNumber(),

                domain.getApplicationStatus(),

                domain.getServiceId(),
                domain.getServiceName(),
                domain.getServiceCategory(),
                domain.getServiceType(),

                applicantDto,

                documents,

                domain.getServiceFormData(),

                domain.getSubmittedAt(),

                domain.getUpdatedAt(),

                domain.getCorrectionRequestedBy(),
                domain.getCorrectionRequestedAt(),
                domain.getCorrectionMessage(),
                domain.getCorrectionCount(),
                com.ethiopiaone.integration.application.service.workflow.TaskNoteService.MAX_CORRECTION_RETURNS,

                domain.getEngineType(),
                domain.getCustomInstanceKey(),

                domain.getFormDefinitionId(),
                domain.getFormVersion()

        );
    }

    public ApplicationSummaryResponse toSummaryResponse(
            CitizenApplication application) {

        return new ApplicationSummaryResponse(

                application.getApplicationNumber(),

                application.getServiceName(),

                application.getApplicantInfo().fullName(),

                application.getApplicationStatus(),

                application.getSubmittedAt()

        );
    }

    public ApplicationStatusUpdateResponse toStatusUpdateResponse(
            CitizenApplication application
    ) {

        return new ApplicationStatusUpdateResponse(
                application.getApplicationNumber(),
                application.getId(),
                application.getApplicationStatus(),
                application.getCurrentWorkflowStep(),
                application.getAssignedAgency(),
                application.getAssignedRole(),
                application.getAssignedOfficer(),
                application.getUpdatedAt()
        );
    }
}