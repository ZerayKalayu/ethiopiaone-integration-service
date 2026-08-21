package com.ethiopiaone.integration.infrastructure.email;

import com.samskivert.mustache.Mustache;
import com.samskivert.mustache.Template;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailNotificationService {

    private final JavaMailSender mailSender;
    private final EmailProperties emailProperties;

    private final Map<String, Template> templateCache = new java.util.concurrent.ConcurrentHashMap<>();

    public void sendApplicationEmail(
            String to,
            String subject,
            String templateName,
            Map<String, Object> variables
    ) {
        if (to == null || to.isBlank()) {
            log.warn("Skipping email — no recipient address for template '{}'", templateName);
            return;
        }

        try {
            String htmlBody = renderTemplate(templateName, variables);
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(emailProperties.getFrom());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            mailSender.send(message);
            log.info("Email sent to '{}' — subject='{}', template='{}'", to, subject, templateName);

        } catch (MessagingException e) {
            log.error("Failed to send email to '{}' — template='{}': {}", to, templateName, e.getMessage());
        }
    }

    private String renderTemplate(String templateName, Map<String, Object> variables) {
        Template template = templateCache.computeIfAbsent(templateName, name -> {
            String path = "templates/email/" + name + ".html";
            try (Reader reader = new InputStreamReader(
                    new ClassPathResource(path).getInputStream(), StandardCharsets.UTF_8)) {
                return Mustache.compiler().compile(reader);
            } catch (IOException e) {
                throw new RuntimeException("Failed to load email template: " + path, e);
            }
        });

        return template.execute(variables);
    }
}
