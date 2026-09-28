package com.ethiopiaone.integration.customwf.infrastructure.engine.handler;

import com.ethiopiaone.integration.customwf.application.port.out.CustomServiceTaskHandler;
import com.ethiopiaone.integration.infrastructure.email.EmailNotificationService;
import com.ethiopiaone.integration.infrastructure.email.EmailProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Camunda-free twin of {@code SendApplicationEmailHandler}. Handles the
 * "send-email" service-task topic on the custom engine: reads process variables
 * (email, fullName, applicationNumber, serviceName) and the {@code emailType}
 * custom header from the BPMN, then sends the matching template via MailHog.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CustomSendApplicationEmailHandler implements CustomServiceTaskHandler {

    private final EmailNotificationService emailService;
    private final EmailProperties emailProperties;

    @Override
    public boolean supports(String taskTopic) {
        return "send-email".equals(taskTopic);
    }

    @Override
    public Map<String, Object> execute(String taskTopic, String instanceKey, String elementId,
                                       Map<String, Object> variables, Map<String, String> customHeaders) {
        String email = getStringVar(variables, "email");
        String fullName = getStringVar(variables, "fullName");
        String applicationNumber = getStringVar(variables, "applicationNumber");
        String serviceName = getStringVar(variables, "serviceName");
        String submittedAt = getStringVar(variables, "submittedAt");

        // emailType is set as a zeebe:taskHeader in the BPMN, not a process variable
        String emailType = customHeaders != null ? customHeaders.get("emailType") : null;

        log.info("Custom engine: sending email type='{}' to '{}' for application '{}' (instance {}, element {})",
                emailType, email, applicationNumber, instanceKey, elementId);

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
        Object val = vars == null ? null : vars.get(key);
        return val != null ? val.toString() : null;
    }
}