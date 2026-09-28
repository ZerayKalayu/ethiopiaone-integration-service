package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomSendApplicationEmailHandler;
import com.ethiopiaone.integration.infrastructure.email.EmailNotificationService;
import com.ethiopiaone.integration.infrastructure.email.EmailProperties;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class CustomSendApplicationEmailHandlerTest {

    private final EmailNotificationService emailService = mock(EmailNotificationService.class);
    private final EmailProperties emailProperties = new EmailProperties();
    private final CustomSendApplicationEmailHandler handler =
            new CustomSendApplicationEmailHandler(emailService, emailProperties);

    @Test
    void supportsOnlySendEmailTopic() {
        assertThat(handler.supports("send-email")).isTrue();
        assertThat(handler.supports("tax-checker")).isFalse();
    }

    @Test
    void sendsApprovedEmailFromVariablesAndHeader() {
        Map<String, Object> result = handler.execute(
                "send-email", "inst-1", "Email_4approved",
                Map.of("email", "abebe@example.com", "fullName", "Abebe",
                        "applicationNumber", "APP-2026-001", "serviceName", "Passport"),
                Map.of("emailType", "application-approved"));

        assertThat(result).containsEntry("emailSent", true)
                .containsEntry("emailType", "application-approved");
        verify(emailService).sendApplicationEmail(
                eq("abebe@example.com"),
                eq(emailProperties.getApplicationApprovedSubject()),
                eq("application-approved"),
                any());
    }

    @Test
    void skipsSendForUnknownEmailType() {
        Map<String, Object> result = handler.execute(
                "send-email", "inst-1", "Email_unknown",
                Map.of("email", "abebe@example.com"),
                Map.of("emailType", "application-mystery"));

        assertThat(result).containsEntry("emailSent", true)
                .containsEntry("emailType", "application-mystery");
        verify(emailService, never()).sendApplicationEmail(any(), any(), any(), any());
    }
}