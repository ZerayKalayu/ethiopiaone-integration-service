// infrastructure/web/controller/WebhookController.java
package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    // No auth annotation — secured via HMAC signature verification below
    @PostMapping("/agency/{agencyCode}")
    public ResponseEntity<Void> receiveAgencyCallback(
            @PathVariable String agencyCode,
            @RequestBody Map<String, Object> payload,
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            HttpServletRequest request
    ) {
        log.info("Received webhook from agencyCode={}", agencyCode);

        if (!isValidSignature(agencyCode, payload, signature)) {
            log.warn("Invalid webhook signature from agencyCode={}", agencyCode);
            return ResponseEntity.status(401).build();
        }

        // TODO: delegate to HandleAgencyWebhookUseCase when wired
        log.info("Webhook payload from agencyCode={}: {}", agencyCode, payload);

        return ResponseEntity.ok().build();
    }

    // ── HMAC Verification (stub — replace with real HMAC-SHA256 impl) ─────────
    private boolean isValidSignature(String agencyCode,
                                     Map<String, Object> payload,
                                     String signature) {
        if (signature == null || signature.isBlank()) {
            log.warn("Missing webhook signature for agencyCode={}", agencyCode);
            return false;
        }
        // Real implementation: HMAC-SHA256(webhookSecret, payload body bytes)
        // Secret fetched from ServiceIntegrationRepository by agencyCode
        return true; // stub: always pass for MVP
    }
}