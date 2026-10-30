package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.CitizenApplicationStatusHistoryRepository;
import com.ethiopiaone.integration.application.port.out.UploadedDocumentRepository;
import com.ethiopiaone.integration.application.service.workflow.CitizenWorkflowOrchestrationService;
import com.ethiopiaone.integration.application.service.workflow.FormSchemaService;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.exception.DuplicateWorkflowStateException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.CitizenApplicationStatusHistory;
import com.ethiopiaone.integration.domain.model.UploadedDocumentRef;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CitizenApplicationService {

    private final CitizenApplicationRepository citizenApplicationRepository;
    private final CitizenApplicationStatusHistoryRepository statusHistoryRepository;
    private final CitizenWorkflowOrchestrationService citizenWorkflowOrchestrationService;
    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final FormSchemaService formSchemaService;


    @Transactional
    public CitizenApplication submit(
            CitizenApplication application
    ) {

        // Pin the form version BEFORE the first write: runtime resolution always
        // hands out the newest PUBLISHED form, so an application that started on
        // v21 must remember v21 or review would silently use v22 once published.
        formSchemaService
                .resolvePublishedForm(application.getServiceId(), application.getServiceType())
                .ifPresent(form -> application.recordFormVersion(form.id(), form.version()));

        CitizenApplication saved =
                citizenApplicationRepository.save(application);

        saveDocumentsToTable(saved);

        saveStatusHistory(
                saved,
                ApplicationStatus.RECEIVED,
                WorkflowStep.SUBMISSION,
                WorkflowOutcome.COMPLETED,
                "citizen",
                "Application submitted"
        );


        return citizenWorkflowOrchestrationService
                .startWorkflowForApplication(saved);
    }


    @Transactional
    public CitizenApplication changeStatus(
            UUID citizenApplicationId,
            ApplicationStatus newStatus,
            WorkflowStep workflowStep,
            WorkflowOutcome workflowOutcome,
            String changedBy,
            String assignedAgency,
            String assignedRole,
            String assignedOfficer,
            String remarks
    ) {


        CitizenApplication application =
                citizenApplicationRepository.findById(citizenApplicationId)
                        .orElseThrow(() ->
                                new CitizenApplicationNotFoundException(citizenApplicationId)
                        );


        boolean noChange =
                application.getApplicationStatus() == newStatus
                        && application.getCurrentWorkflowStep() == workflowStep;


        if (noChange) {
            throw new DuplicateWorkflowStateException(
                    newStatus,
                    workflowStep
            );
        }


        application.changeStatus(
                newStatus,
                workflowStep,
                workflowOutcome,
                assignedAgency,
                assignedRole,
                assignedOfficer,
                remarks
        );


        CitizenApplication saved =
                citizenApplicationRepository.save(application);


        saveStatusHistory(
                saved,
                newStatus,
                workflowStep,
                workflowOutcome,
                changedBy,
                remarks
        );


        return saved;
    }


    private void saveStatusHistory(
            CitizenApplication application,
            ApplicationStatus applicationStatus,
            WorkflowStep workflowStep,
            WorkflowOutcome workflowOutcome,
            String changedBy,
            String remarks
    ) {



        CitizenApplicationStatusHistory history =
                CitizenApplicationStatusHistory.builder()
                        .historyId(UUID.randomUUID())

                        // FK -> citizen_applications.id
                        .citizenApplicationId(
                                application.getId()
                        )

                        .applicationStatus(applicationStatus)

                        .workflowStep(workflowStep)

                        .workflowOutcome(workflowOutcome)

                        .statusDateTime(
                                LocalDateTime.now()
                        )

                        .changedBy(changedBy)

                        .remarks(remarks)

                        .build();


        statusHistoryRepository.save(history);
    }

    private void saveDocumentsToTable(CitizenApplication application) {
        List<UploadedDocumentRef> docs = application.getUploadedDocuments();
        if (docs == null || docs.isEmpty()) {
            return;
        }

        for (UploadedDocumentRef ref : docs) {
            try {
                String objectName = extractObjectName(ref.storageUrl());

                com.ethiopiaone.integration.domain.model.UploadedDocument doc =
                        new com.ethiopiaone.integration.domain.model.UploadedDocument(
                                ref.id() != null ? ref.id() : java.util.UUID.randomUUID(),
                                application.getApplicationId(),
                                ref.originalFileName(),
                                ref.contentType(),
                                ref.size(),
                                "citizen-docs",
                                objectName,
                                ref.storageUrl(),
                                LocalDateTime.now()
                        );

                uploadedDocumentRepository.save(doc);
            } catch (Exception ex) {
                log.warn("Failed to migrate document {} to uploaded_documents table: {}",
                        ref.originalFileName(), ex.getMessage());
            }
        }

        log.info("Saved {} documents to uploaded_documents for application {}",
                docs.size(), application.getApplicationNumber());
    }

    private String extractObjectName(String storageUrl) {
        if (storageUrl == null || storageUrl.isBlank()) {
            return "unknown";
        }
        String withoutQuery = storageUrl.split("\\?")[0];
        String bucket = "/citizen-docs/";
        int idx = withoutQuery.indexOf(bucket);
        if (idx == -1) {
            return withoutQuery.substring(withoutQuery.lastIndexOf('/') + 1);
        }
        return withoutQuery.substring(idx + bucket.length());
    }
}
