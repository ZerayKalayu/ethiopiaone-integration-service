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
}
