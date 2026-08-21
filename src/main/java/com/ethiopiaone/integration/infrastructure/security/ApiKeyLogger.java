// infrastructure/security/ApiKeyLogger.java
package com.ethiopiaone.integration.infrastructure.security;

import com.ethiopiaone.integration.application.port.out.ApiKeyAccessLogRepository;
import com.ethiopiaone.integration.domain.model.ApiKeyAccessLog;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApiKeyLogger {

    // ← Injects the PORT (interface), not the JPA repo directly
    private final ApiKeyAccessLogRepository logRepository;

    @Async
    public void log(
            String apiKeyHash,
            String keyPrefix,
            String consumerService,
            HttpServletRequest request,
            int responseStatus,
            long responseTimeMs
    ) {
        try {
            ApiKeyAccessLog entry = ApiKeyAccessLog.of(
                    apiKeyHash,
                    keyPrefix,
                    consumerService,
                    request.getRequestURI(),
                    request.getMethod(),
                    getClientIp(request),
                    responseStatus,
                    responseTimeMs
            );

            logRepository.save(entry);

            log.debug("Access logged: consumer={} endpoint={} applicationStatus={} {}ms",
                    consumerService,
                    request.getRequestURI(),
                    responseStatus,
                    responseTimeMs);

        } catch (Exception ex) {
            log.warn("Failed to save API key access log: {}", ex.getMessage());
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}