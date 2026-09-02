package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.TaskNoteRepository;
import com.ethiopiaone.integration.domain.enums.NoteType;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.TaskNote;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Services the threaded comment / correction conversation on a citizen
 * application. Persists notes and drives the officer -> citizen correction
 * loop's bookkeeping (increment counter, clear pending correction on
 * resubmission).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskNoteService {

    public static final int MAX_CORRECTION_RETURNS = 3;

    private final TaskNoteRepository taskNoteRepository;
    private final CitizenApplicationRepository citizenApplicationRepository;

    /**
     * Records a plain comment from any actor on an application.
     */
    @Transactional
    public TaskNote addComment(
            String applicationNumber,
            String author,
            String authorRole,
            String body
    ) {
        CitizenApplication application = findApplication(applicationNumber);
        return save(application, null, author, authorRole, body,
                NoteType.COMMENT, null);
    }

    /**
     * Records an officer's decision to send the application back to the
     * citizen for correction. Increments the correction counter and rejects
     * (via exception) once the configured cap is reached, forcing a terminal
     * rejection instead.
     *
     * @return the saved note
     */
    @Transactional
    public TaskNote recordCorrectionRequest(
            String applicationNumber,
            UUID workflowTaskId,
            String author,
            String authorRole,
            String reason,
            WorkflowStep stepToReturn
    ) {
        CitizenApplication application = findApplication(applicationNumber);

        if (application.currentCorrectionCount() >= MAX_CORRECTION_RETURNS) {
            throw new IllegalStateException(
                    "Application " + applicationNumber
                            + " has reached the maximum of " + MAX_CORRECTION_RETURNS
                            + " correction returns and must be rejected.");
        }

        application.requestCorrection(author, reason);
        citizenApplicationRepository.save(application);

        TaskNote note = save(application, workflowTaskId, author, authorRole,
                reason, NoteType.CORRECTION_REQUEST, stepToReturn);

        log.info("Correction requested on application {} by {} (return {} of {})",
                applicationNumber, author,
                application.currentCorrectionCount(), MAX_CORRECTION_RETURNS);

        return note;
    }

    /**
     * Records the citizen's resubmission, clears the pending correction state
     * and returns the application to UNDER_REVIEW at the target workflow step
     * so it can re-enter review.
     */
    @Transactional
    public TaskNote recordResubmission(
            String applicationNumber,
            String citizenUsername,
            String message,
            WorkflowStep targetStep
    ) {
        CitizenApplication application = findApplication(applicationNumber);
        application.clearCorrectionState();
        application.changeStatus(
                com.ethiopiaone.integration.domain.enums.ApplicationStatus.UNDER_REVIEW,
                targetStep != null ? targetStep : WorkflowStep.DOCUMENT_VERIFICATION,
                com.ethiopiaone.integration.domain.enums.WorkflowOutcome.STARTED,
                application.getAssignedAgency(),
                application.getAssignedRole(),
                application.getAssignedOfficer(),
                message
        );
        citizenApplicationRepository.save(application);

        return save(application, null, citizenUsername, "CITIZEN",
                message != null && !message.isBlank()
                        ? message : "Citizen resubmitted the application",
                NoteType.RESUBMISSION, null);
    }

    /**
     * Lists the threaded notes for one application, oldest first.
     */
    @Transactional(readOnly = true)
    public List<TaskNote> listNotes(UUID applicationId) {
        return taskNoteRepository.findByApplicationId(applicationId);
    }

    /**
     * Lists the threaded notes for an application resolved by its number.
     */
    @Transactional(readOnly = true)
    public List<TaskNote> listNotesForApplicationNumber(String applicationNumber) {
        CitizenApplication application = findApplication(applicationNumber);
        return listNotes(application.getId());
    }

    private TaskNote save(
            CitizenApplication application,
            UUID workflowTaskId,
            String author,
            String authorRole,
            String body,
            NoteType type,
            WorkflowStep step
    ) {
        return taskNoteRepository.save(
                TaskNote.builder()
                        .applicationId(application.getId())
                        .workflowTaskId(workflowTaskId)
                        .author(author != null ? author : "system")
                        .authorRole(authorRole)
                        .body(body)
                        .noteType(type)
                        .correctionStep(step)
                        .createdAt(LocalDateTime.now())
                        .build()
        );
    }

    private CitizenApplication findApplication(String applicationNumber) {
        return citizenApplicationRepository.findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationNumber));
    }
}
