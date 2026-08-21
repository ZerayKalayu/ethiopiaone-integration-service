package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.port.out.ServiceTaskHandler;
import com.ethiopiaone.integration.infrastructure.email.EmailNotificationService;
import com.ethiopiaone.integration.infrastructure.email.EmailProperties;
import io.camunda.zeebe.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Handles the "send-email" Zeebe service task. Reads process variables
 * (email, fullName, applicationNumber, serviceName) and sends an HTML
 * email notification to the applicant.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SendApplicationEmailHandler implements ServiceTaskHandler {

    private final EmailNotificationService emailService;
    private final EmailProperties emailProperties;

    @Override
    public boolean supports(String jobType) {
        return "send-email".equals(jobType);
    }

    @Override
    public Map<String, Object> execute(ActivatedJob job) {
        Map<String, Object> vars = job.getVariablesAsMap();
        Map<String, String> headers = job.getCustomHeaders();

        String email = getStringVar(vars, "email");
        String fullName = getStringVar(vars, "fullName");
        String applicationNumber = getStringVar(vars, "applicationNumber");
        String serviceName = getStringVar(vars, "serviceName");
        String submittedAt = getStringVar(vars, "submittedAt");

        // emailType is set as a zeebe:taskHeader in the BPMN, not a process variable
        String emailType = headers.get("emailType");

        log.info("Sending email type='{}' to '{}' for application '{}'", emailType, email, applicationNumber);

        Map<String, Object> templateVars = new HashMap<>();
        templateVars.put("fullName", fullName != null ? fullName : "Applicant");
        templateVars.put("applicationNumber", applicationNumber != null ? applicationNumber : "N/A");
        templateVars.put("serviceName", serviceName != null ? serviceName : "Government Service");
        templateVars.put("submittedAt", submittedAt != null ? submittedAt : "N/A");

        switch (emailType != null ? emailType : "") {
            case "application-received" -> emailService.sendApplicationEmail(
                    email,
                    emailProperties.getApplicationReceivedSubject(),
                    "application-received",
                    templateVars
            );
            case "application-approved" -> emailService.sendApplicationEmail(
                    email,
                    emailProperties.getApplicationApprovedSubject(),
                    "application-approved",
                    templateVars
            );
            case "application-docs-rejected" -> emailService.sendApplicationEmail(
                    email,
                    emailProperties.getApplicationDocsRejectedSubject(),
                    "application-docs-rejected",
                    templateVars
            );
            case "application-payment-rejected" -> emailService.sendApplicationEmail(
                    email,
                    emailProperties.getApplicationPaymentRejectedSubject(),
                    "application-payment-rejected",
                    templateVars
            );
            case "application-final-rejected" -> emailService.sendApplicationEmail(
                    email,
                    emailProperties.getApplicationFinalRejectedSubject(),
                    "application-final-rejected",
                    templateVars
            );
            default -> log.warn("Unknown emailType '{}' — skipping email", emailType);
        }

        return Map.of("emailSent", true, "emailType", emailType != null ? emailType : "none");
    }

    private String getStringVar(Map<String, Object> vars, String key) {
        Object val = vars.get(key);
        return val != null ? val.toString() : null;
    }
}
