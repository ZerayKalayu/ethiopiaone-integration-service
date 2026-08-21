/*
// infrastructure/security/ApiKeyAuthenticationFilter.java
package com.ethiopiaone.integration.infrastructure.security;

import com.ethiopiaone.integration.application.port.out.ApiKeyRepository;
import com.ethiopiaone.integration.application.service.ApiKeyGenerationService;
import com.ethiopiaone.integration.domain.enums.ApiKeyStatus;
import com.ethiopiaone.integration.domain.model.ApiKey;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private static final String API_KEY_HEADER = "X-Api-Key";

    private static final List<String> API_KEY_EXCLUDED_PATHS = List.of(
            "/actuator/health",
            "/actuator/info",
            "/api/test",
            "/swagger-ui",
            "/v3/api-docs",
            "/api/v1/webhooks",
            // API Key Management
            "/api/v1/api-keys"
    );

    private final ApiKeyRepository apiKeyRepository;
    private final ApiKeyLogger apiKeyLogger;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty()) {
            path = path.substring(contextPath.length());
        }

       */
/* if (isPublicPath(path)) {
            filterChain.doFilter(request, response);
            return;
        }*//*


        // ✅ FIX: Proper excluded path bypass
        if (isExcludedPath(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        long startTime = System.currentTimeMillis();
        String rawApiKey = request.getHeader(API_KEY_HEADER);

        // Missing key
        if (rawApiKey == null || rawApiKey.isBlank()) {
            log.warn("API Key missing — path={} ip={}",
                    path, request.getRemoteAddr());
            writeError(response,
                    HttpStatus.UNAUTHORIZED,
                    "API key required",
                    "Include X-Api-Key header with your request");
            return;
        }

        // Hash and lookup
        String keyHash = ApiKeyGenerationService.sha256(rawApiKey);
        Optional<ApiKey> apiKeyOpt = apiKeyRepository.findByKeyHash(keyHash);

        // Not found
        if (apiKeyOpt.isEmpty()) {
            log.warn("Invalid API Key — path={} prefix={}",
                    path, safePrefix(rawApiKey));
            writeError(response,
                    HttpStatus.UNAUTHORIZED,
                    "Invalid API key",
                    "The provided API key does not exist");
            return;
        }

        ApiKey apiKey = apiKeyOpt.get();

        // Revoked
        if (apiKey.getStatus() == ApiKeyStatus.REVOKED) {
            log.warn("Revoked API Key used — prefix={} consumer={}",
                    apiKey.getKeyPrefix(), apiKey.getConsumerService());
            */
/*logAccess(apiKeyLogger, apiKey, request,
                    HttpStatus.UNAUTHORIZED.value(),
                    System.currentTimeMillis() - startTime);*//*

            writeError(response, HttpStatus.UNAUTHORIZED,
                    "API key revoked",
                    "This key has been revoked. Request a new one.");
            return;
        }

        // Expired
        if (apiKey.getExpiresAt() != null &&
                apiKey.getExpiresAt().isBefore(LocalDateTime.now())) {
            log.warn("Expired API Key — prefix={} expiredAt={}",
                    apiKey.getKeyPrefix(), apiKey.getExpiresAt());
           */
/* logAccess(apiKeyLogger, apiKey, request,
                    HttpStatus.UNAUTHORIZED.value(),
                    System.currentTimeMillis() - startTime);*//*

            writeError(response, HttpStatus.UNAUTHORIZED,
                    "API key expired",
                    "This key expired at " + apiKey.getExpiresAt()
                            + ". Request a new one.");
            return;
        }

        // Add to ApiKeyAuthenticationFilter — after expiry check, before markUsed()
        // Endpoint scoping check
        if (!isEndpointAllowed(apiKey.getAllowedEndpoints(), path)) {
            log.warn("API Key not scoped for endpoint — prefix={} path={}",
                    apiKey.getKeyPrefix(), path);
            writeError(response, HttpStatus.FORBIDDEN,
                    "Endpoint not allowed",
                    "This API key is not authorized for: " + path);
            return;
        }

        // ✅ Valid — update last used
        apiKeyRepository.save(apiKey.markUsed());

        // ✅ CRITICAL FIX: create Spring Security Authentication
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        apiKey.getConsumerService(),   // principal
                        null,
                        List.of(new SimpleGrantedAuthority("API_KEY"))
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        // Attach consumer info for downstream use
        request.setAttribute("apiKeyConsumer", apiKey.getConsumerService());
        request.setAttribute("apiKeyAgencyCode", apiKey.getAgencyCode());

        log.debug("API Key valid — consumer={} agency={} path={}",
                apiKey.getConsumerService(), apiKey.getAgencyCode(), path);

        // Continue filter chain
        filterChain.doFilter(request, response);

        // Log AFTER request completes (so we have response applicationStatus)
        long elapsed = System.currentTimeMillis() - startTime;
        //logAccess(apiKeyLogger, apiKey, request, response.getStatus(), elapsed);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

   */
/* private boolean isPublicPath(String path) {
        return API_KEY_EXCLUDED_PATHS.stream().anyMatch(path::startsWith);
    }*//*


    private String safePrefix(String key) {
        return key.substring(0, Math.min(16, key.length()));
    }

    private void logAccess(ApiKeyLogger logger,
                           ApiKey apiKey,
                           HttpServletRequest request,
                           int applicationStatus,
                           long elapsed) {
        logger.log(
                apiKey.getKeyHash(),
                apiKey.getKeyPrefix(),
                apiKey.getConsumerService(),
                request,
                applicationStatus,
                elapsed
        );
    }

    private void writeError(HttpServletResponse response,
                            HttpStatus applicationStatus,
                            String error,
                            String message) throws IOException {
        response.setStatus(applicationStatus.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), Map.of(
                "applicationStatus", applicationStatus.value(),
                "error", error,
                "message", message,
                "timestamp", LocalDateTime.now().toString()
        ));
    }

    // Helper method in ApiKeyAuthenticationFilter
    private boolean isEndpointAllowed(String allowedEndpoints, String path) {
        if (allowedEndpoints == null || allowedEndpoints.isBlank()) {
            return true;   // null = all endpoints allowed
        }
        return java.util.Arrays.stream(allowedEndpoints.split(","))
                .map(String::trim)
                .anyMatch(path::startsWith);
    }

    private boolean isExcludedPath(String path) {
        return API_KEY_EXCLUDED_PATHS.stream()
                .anyMatch(path::startsWith);
    }
}*/
