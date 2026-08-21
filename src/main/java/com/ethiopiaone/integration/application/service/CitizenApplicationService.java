package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.CitizenApplicationStatusHistoryRepository;
import com.ethiopiaone.integration.application.service.workflow.CitizenWorkflowOrchestrationService;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.exception.DuplicateWorkflowStateException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.CitizenApplicationStatusHistory;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CitizenApplicationService {

    private final CitizenApplicationRepository citizenApplicationRepository;
    private final CitizenApplicationStatusHistoryRepository statusHistoryRepository;
    private final CitizenWorkflowOrchestrationService citizenWorkflowOrchestrationService;


    @Transactional
    public CitizenApplication submit(
            CitizenApplication application
    ) {

        CitizenApplication saved =
                citizenApplicationRepository.save(application);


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
}
