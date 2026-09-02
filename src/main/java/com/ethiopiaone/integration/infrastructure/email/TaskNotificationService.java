package com.ethiopiaone.integration.infrastructure.email;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.service.workflow.UserWorkflowRoleService;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Sends task assignment notification emails to all users holding the required
 * workflow role when a new unclaimed task is synced into the system.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskNotificationService {

    private final EmailNotificationService emailNotificationService;
    private final EmailProperties emailProperties;
    private final UserWorkflowRoleService userWorkflowRoleService;
    private final CitizenApplicationRepository citizenApplicationRepository;

    /**
     * Notifies all users with the given workflow role that a task is pending.
     */
    public void notifyRoleAssigned(
            String workflowRole,
            String taskName,
            String applicationNumber,
            String serviceName
    ) {
        if (workflowRole == null || workflowRole.isBlank()) {
            log.debug("No workflow role — skipping task assignment notification");
            return;
        }

        if (serviceName == null && applicationNumber != null) {
            serviceName = citizenApplicationRepository.findByApplicationNumber(applicationNumber)
                    .map(CitizenApplication::getServiceName)
                    .orElse(null);
        }

        List<UserWorkflowRole> users = userWorkflowRoleService.findActiveByWorkflowRole(workflowRole);
        if (users.isEmpty()) {
            log.warn("No users with role '{}' to notify for application {}", workflowRole, applicationNumber);
            return;
        }

        for (UserWorkflowRole user : users) {
            String toEmail = user.getEmail();
            if (toEmail == null || toEmail.isBlank()) continue;

            emailNotificationService.sendApplicationEmail(
                    toEmail,
                    emailProperties.getTaskAssignmentSubject(),
                    "task-assignment",
                    Map.of(
                            "fullName", user.getDisplayName() != null ? user.getDisplayName() : "Workflow User",
                            "taskName", taskName != null ? taskName : "Unnamed Task",
                            "applicationNumber", applicationNumber != null ? applicationNumber : "",
                            "serviceName", serviceName != null ? serviceName : "",
                            "requiredRole", workflowRole
                    )
            );
        }

        log.info("Task assignment notification sent to {} user(s) with role '{}' for application {}",
                users.size(), workflowRole, applicationNumber);
    }

    /**
     * Emails the citizen that their application has been sent back for
     * correction. Includes the officer's reason, the current return count and
     * the cap so they know how many chances remain.
     */
    public void notifyCorrectionRequested(
            String applicationNumber,
            String correctionReason,
            String correctionStep,
            int correctionCount,
            int maxCorrections
    ) {
        CitizenApplication app = citizenApplicationRepository
                .findByApplicationNumber(applicationNumber)
                .orElse(null);
        if (app == null || app.getApplicantInfo() == null) {
            log.warn("Cannot send correction email for {} - application/applicant missing", applicationNumber);
            return;
        }

        String toEmail = app.getApplicantInfo().email();
        if (toEmail == null || toEmail.isBlank()) {
            toEmail = lookupCitizenEmail(applicationNumber);
        }
        if (toEmail == null || toEmail.isBlank()) {
            log.warn("No applicant email to notify for correction on {}", applicationNumber);
            return;
        }

        emailNotificationService.sendApplicationEmail(
                toEmail,
                emailProperties.getCorrectionRequestedSubject(),
                "correction-requested",
                Map.of(
                        "fullName", app.getApplicantInfo().fullName() != null
                                ? app.getApplicantInfo().fullName() : "Applicant",
                        "applicationNumber", applicationNumber,
                        "serviceName", app.getServiceName() != null ? app.getServiceName() : "",
                        "correctionStep", correctionStep != null ? correctionStep : "",
                        "correctionReason", correctionReason != null ? correctionReason : "",
                        "correctionCount", correctionCount,
                        "maxCorrections", maxCorrections
                )
        );

        log.info("Correction requested email sent to '{}' for application {}",
                toEmail, applicationNumber);
    }

    private String lookupCitizenEmail(String applicationNumber) {
        return citizenApplicationRepository.findByApplicationNumber(applicationNumber)
                .filter(app -> app.getApplicantInfo() != null)
                .map(app -> app.getApplicantInfo().email())
                .orElse(null);
    }
}
