package com.ethiopiaone.integration.infrastructure.agency;

import com.ethiopiaone.integration.application.port.out.AgencyAdapter;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Component
public class RestAgencyAdapter implements AgencyAdapter {

    @Override
    public AgencyResponse forward(ServiceRequest request, ServiceIntegration config) {

        log.info("RestAgencyAdapter forwarding ref={} integrationId={}",
                request.getReferenceNumber(), config.getId());

        try {
            WebClient.Builder builder = WebClient.builder()
                    .baseUrl(config.getBaseUrl());

            // -----------------------------
            // Default headers
            // -----------------------------
            builder.defaultHeader("Content-Type",
                    resolveContentType(config));

            if (config.getApiKey() != null) {
                builder.defaultHeader("X-API-KEY", config.getApiKey());
            }

            WebClient client = builder.build();

            Map<?, ?> agencyResp = client.post()
                    .uri("/requests")
                    .bodyValue(Map.of(
                            "applicationNumber", request.getReferenceNumber(),
                            "serviceId", request.getServiceId().toString(),
                            "payload", request.getSubmissionPayload()
                    ))
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(config.getTimeoutSeconds()))
                    .block();

            return new AgencyResponse(
                    true,
                    agencyResp != null ? String.valueOf(agencyResp.get("externalRef")) : null,
                    agencyResp != null ? (Map<String, Object>) agencyResp : Map.of(),
                    LocalDateTime.now().plusDays(5),
                    null
            );

        } catch (Exception ex) {

            log.error("RestAgencyAdapter failed for ref={} integrationId={}: {}",
                    request.getReferenceNumber(),
                    config.getId(),
                    ex.getMessage());

            return new AgencyResponse(
                    false,
                    null,
                    null,
                    null,
                    ex.getMessage()
            );
        }
    }

    @Override
    public boolean testConnection(ServiceIntegration config) {

        try {
            WebClient client = WebClient.builder()
                    .baseUrl(config.getBaseUrl())
                    .build();

            client.get()
                    .uri("/health")
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(Duration.ofSeconds(5))
                    .block();

            return true;

        } catch (Exception ex) {

            log.warn("RestAgencyAdapter testConnection failed integrationId={}: {}",
                    config.getId(),
                    ex.getMessage());

            return false;
        }
    }

    /**
     * Centralized content-type mapping from domain enum → HTTP header
     */
    private String resolveContentType(ServiceIntegration config) {

        if (config.getContentType() == null) {
            return "application/json";
        }

        return switch (config.getContentType()) {
            case APPLICATION_JSON -> "application/json";
            case APPLICATION_XML -> "application/xml";
            case FORM_URLENCODED -> "application/x-www-form-urlencoded";
            case MULTIPART_FORM_DATA -> "multipart/form-data";
        };
    }
}