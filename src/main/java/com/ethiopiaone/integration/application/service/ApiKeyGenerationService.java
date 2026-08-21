package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.out.ApiKeyRepository;
import com.ethiopiaone.integration.domain.enums.ApiKeyEnvironment;
import com.ethiopiaone.integration.domain.enums.ApiKeyStatus;
import com.ethiopiaone.integration.domain.enums.ContentType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.ApiKey;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyGenerationService {

    private final ApiKeyRepository apiKeyRepository;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    // =========================================================
    // DTO
    // =========================================================
    public record CreatedApiKey(
            UUID id,
            String rawKey,
            String keyPrefix,
            String name,
            String consumerService,
            String agencyCode,
            ApiKeyEnvironment environment,
            LocalDateTime expiresAt
    ) {}

    // =========================================================
    // GENERATE KEY
    // =========================================================
    @Transactional
    public CreatedApiKey generateKey(
            String name,
            String consumerService,
            String agencyCode,
            ApiKeyEnvironment environment,
            LocalDateTime expiresAt,
            String clientId,
            String clientSecret
    ) {

        // 1. Generate ONE raw key (source of truth)
        String rawKey = buildRawKey(environment);

        // 2. Build entity
        ApiKey apiKey = ApiKey.builder()
                .id(UUID.randomUUID())

                // Identity
                .name(name)
                .consumerService(consumerService)
                .agencyCode(agencyCode)

                // Auth
                .clientId(clientId)
                .clientSecret(clientSecret)

                // Environment & applicationStatus
                .environment(environment)
                .status(ApiKeyStatus.ACTIVE)
                .enabled(true)

                // Defaults
                .rateLimit(100)
                .timeoutSeconds(30)
                .cacheTtlSeconds(60)
                .circuitBreakerEnabled(false)
                .idempotencyEnabled(false)

                // Integration defaults
                .integrationType(IntegrationType.REST_API)
                .contentType(ContentType.APPLICATION_JSON)

                // Lifecycle
                .createdAt(LocalDateTime.now())
                .expiresAt(expiresAt)

                // Security
                .keyPrefix(extractPrefix(rawKey))
                .keyHash(sha256(rawKey))

                .build();

        // 3. Persist
        apiKeyRepository.save(apiKey);

        // 4. Return raw key ONLY ONCE
        return new CreatedApiKey(
                apiKey.getId(),
                rawKey,
                apiKey.getKeyPrefix(),
                apiKey.getName(),
                apiKey.getConsumerService(),
                apiKey.getAgencyCode(),
                apiKey.getEnvironment(),
                apiKey.getExpiresAt()
        );
    }

    // =========================================================
    // ROTATE KEY
    // =========================================================
    @Transactional
    public CreatedApiKey rotateKey(UUID existingKeyId,
                                   LocalDateTime newExpiresAt) {

        ApiKey existing = apiKeyRepository.findById(existingKeyId)
                .orElseThrow(() ->
                        new IllegalArgumentException("API Key not found: " + existingKeyId));

        // revoke old key
        apiKeyRepository.save(existing.revoke());

        // generate new key with same identity
        return generateKey(
                existing.getName() + "-rotated",
                existing.getConsumerService(),
                existing.getAgencyCode(),
                existing.getEnvironment(),
                newExpiresAt,
                existing.getClientId(),
                existing.getClientSecret()
        );
    }

    // =========================================================
    // RAW KEY GENERATION
    // =========================================================
    private String buildRawKey(ApiKeyEnvironment environment) {

        byte[] randomBytes = new byte[24];
        SECURE_RANDOM.nextBytes(randomBytes);

        String randomPart = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        String env = (environment == ApiKeyEnvironment.TEST) ? "test" : "live";

        return "eth1_" + env + "_" + randomPart;
    }

    // =========================================================
    // PREFIX EXTRACTION
    // =========================================================
    private String extractPrefix(String rawKey) {
        if (rawKey == null) return null;

        String[] parts = rawKey.split("_");

        if (parts.length >= 3) {
            return parts[0] + "_" + parts[1] + "_" + parts[2].substring(0, Math.min(6, parts[2].length()));
        }

        return rawKey.substring(0, Math.min(rawKey.length(), 20));
    }

    // =========================================================
    // HASHING
    // =========================================================
    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes());
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            throw new RuntimeException("SHA-256 hashing failed", ex);
        }
    }
}