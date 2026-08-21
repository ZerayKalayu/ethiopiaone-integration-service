package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.out.ApiKeyAccessLogRepository;
import com.ethiopiaone.integration.application.port.out.ApiKeyRepository;
import com.ethiopiaone.integration.application.service.ApiKeyGenerationService;
import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;
import com.ethiopiaone.integration.domain.model.ApiKey;

import com.ethiopiaone.integration.domain.model.ApiKeyAccessLog;
import com.ethiopiaone.integration.infrastructure.web.dto.apikey.AccessLogResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.apikey.ApiKeyListItem;
import com.ethiopiaone.integration.infrastructure.web.dto.apikey.CreateApiKeyRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.apikey.CreateApiKeyResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {

    private final ApiKeyGenerationService generationService;
    private final ApiKeyRepository apiKeyRepository;
    // ← Uses PORT interface, not JPA repository
    private final ApiKeyAccessLogRepository logRepository;

    // =========================================================
    // DTOs
    // =========================================================




    // =========================================================
    // CREATE API KEY
    // =========================================================

    @PostMapping("/admin")
    //@PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CreateApiKeyResponse> create(
            @Valid @RequestBody CreateApiKeyRequest request
    ) {

        ApiKeyGenerationService.CreatedApiKey created =
                generationService.generateKey(
                        request.name(),
                        request.consumerService(),
                        request.agencyCode(),
                        request.environment(),
                        request.expiresAt(),
                        request.clientId(),
                        request.clientSecret()
                );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new CreateApiKeyResponse(
                        created.id(),
                        created.rawKey(),
                        created.keyPrefix(),
                        created.name(),
                        created.consumerService(),
                        created.agencyCode(),
                        created.environment(),
                        created.expiresAt(),
                        "⚠ Store this key securely. It will never be shown again."
                ));
    }

    // =========================================================
    // LIST ALL KEYS
    // =========================================================

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<List<ApiKeyListItem>> listAll() {

        List<ApiKeyListItem> keys = apiKeyRepository.findAll()
                .stream()
                .map(this::toListItem)
                .toList();

        return ResponseEntity.ok(keys);
    }

    // =========================================================
    // GET BY ID
    // =========================================================

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiKeyListItem> getById(@PathVariable UUID id) {

        return apiKeyRepository.findById(id)
                .map(k -> ResponseEntity.ok(toListItem(k)))
                .orElse(ResponseEntity.notFound().build());
    }

    // =========================================================
    // REVOKE KEY
    // =========================================================

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<Void> revoke(@PathVariable UUID id) {

        ApiKey key = apiKeyRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("API Key not found: " + id));

        apiKeyRepository.save(key.revoke());

        return ResponseEntity.noContent().build();
    }

    // =========================================================
    // ROTATE KEY
    // =========================================================

    @PostMapping("/{id}/rotate")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<CreateApiKeyResponse> rotate(
            @PathVariable UUID id,
            @RequestParam(required = false) LocalDateTime newExpiresAt
    ) {

        ApiKeyGenerationService.CreatedApiKey rotated =
                generationService.rotateKey(id, newExpiresAt);

        return ResponseEntity.status(HttpStatus.CREATED).body(
                new CreateApiKeyResponse(
                        rotated.id(),
                        rotated.rawKey(),
                        rotated.keyPrefix(),
                        rotated.name(),
                        rotated.consumerService(),
                        rotated.agencyCode(),
                        rotated.environment(),
                        rotated.expiresAt(),
                        "⚠ Old key revoked. New key must be stored immediately."
                )
        );
    }



    // =========================================================
    // MAPPING
    // =========================================================

    private ApiKeyListItem toListItem(ApiKey k) {
        return new ApiKeyListItem(
                k.getId(),
                k.getKeyPrefix(),
                k.getName(),
                k.getConsumerService(),
                k.getAgencyCode(),
                k.getEnvironment().name(),
                k.getStatus().name(),
                k.isEnabled(),
                k.getCreatedAt(),
                k.getExpiresAt(),
                k.getLastUsedAt(),
                k.getRevokedAt()
        );
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ACCESS LOG ENDPOINTS
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * GET /api/v1/api-keys/{id}/logs?limit=50
     * Returns the most recent N access log entries for a specific API key.
     * Uses port method: findRecentByApiKeyHash(hash, limit)
     */
    @GetMapping("/{id}/logs")
    @PreAuthorize("hasRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<List<AccessLogResponse>> getLogsByKeyId(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "50") int limit
    ) {
        ApiKey key = apiKeyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "API Key not found: " + id));

        List<AccessLogResponse> logs = logRepository
                // ← calls PORT method — defined in ApiKeyAccessLogRepository
                .findRecentByApiKeyHash(key.getKeyHash(), limit)
                .stream()
                .map(this::toAccessLogResponse)
                .toList();

        return ResponseEntity.ok(logs);
    }

    /**
     * GET /api/v1/api-keys/logs/consumer/{consumerService}
     * Returns all access logs for a specific consumer service.
     * Uses port method: findByConsumerService(consumerService)
     */
    @GetMapping("/logs/consumer/{consumerService}")
    @PreAuthorize("hasRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<List<AccessLogResponse>> getLogsByConsumer(
            @PathVariable String consumerService
    ) {
        List<AccessLogResponse> logs = logRepository
                // ← calls PORT method — defined in ApiKeyAccessLogRepository
                .findByConsumerService(consumerService)
                .stream()
                .map(this::toAccessLogResponse)
                .toList();

        return ResponseEntity.ok(logs);
    }

    /**
     * GET /api/v1/api-keys/logs/recent?since=2025-01-01T00:00:00
     * Returns all access logs after a given timestamp.
     * Uses port method: findByTimestampAfter(since)
     */
    @GetMapping("/logs/recent")
    @PreAuthorize("hasRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<List<AccessLogResponse>> getRecentLogs(
            @RequestParam(defaultValue = "#{T(java.time.LocalDateTime).now().minusHours(24)}")
            LocalDateTime since
    ) {
        List<AccessLogResponse> logs = logRepository
                .findByTimestampAfter(since)
                .stream()
                .map(this::toAccessLogResponse)
                .toList();

        return ResponseEntity.ok(logs);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════════════════════════


    private AccessLogResponse toAccessLogResponse(ApiKeyAccessLog l) {
        return new AccessLogResponse(
                l.keyPrefix(),
                l.consumerService(),
                l.endpoint(),
                l.httpMethod(),
                l.clientIp(),
                l.responseStatus(),
                l.responseTimeMs(),
                l.timestamp()
        );
    }

}