package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.in.integration.*;
import com.ethiopiaone.integration.application.port.out.ServiceIntegrationRepository;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.exception.ServiceIntegrationNotFoundException;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceIntegrationService implements
        CreateServiceIntegrationUseCase,
        GetServiceIntegrationByIdUseCase,
        UpdateServiceIntegrationUseCase,
        EnableDisableIntegrationUseCase{

    private final ServiceIntegrationRepository repository;

    @Override
    @Transactional
    public ServiceIntegration create(CreateServiceIntegrationUseCase.Command command) {

        log.info("Creating service integration for baseUrl={}",
                command.baseUrl());

        ServiceIntegration integration = ServiceIntegration.create(
                        command.integrationType(),
                        command.baseUrl(),
                        command.apiVersion(),
                        command.timeoutSeconds(),
                        command.contentType(),
                        command.description()
                ).toBuilder()
                // Authentication
                .apiKey(command.apiKey())
                .apiSecret(command.apiSecret())
                .clientId(command.clientId())
                .clientSecret(command.clientSecret())
                .authType(command.authType())
                .tokenUrl(command.tokenUrl())
                .username(command.username())
                .password(command.password())
                .scope(command.scope())
                .audience(command.audience())

                // Runtime
                .idempotencyEnabled(command.idempotencyEnabled())
                .circuitBreakerEnabled(command.circuitBreakerEnabled())
                .rateLimit(command.rateLimit())
                .cacheTtlSeconds(command.cacheTtlSeconds())

                // HTTP
                .httpMethod(command.httpMethod())
                .destinationPath(command.destinationPath())
                .payloadTemplate(command.payloadTemplate())
                .headersJson(command.headersJson())

                // Webhook
                .webhookUrl(command.webhookUrl())
                .webhookSecret(command.webhookSecret())

                .build();

        return repository.save(integration);
    }

    @Override
    @Transactional
    public ServiceIntegration update(UpdateServiceIntegrationUseCase.Command command) {

        log.info("Updating service integration id={}",
                command.integrationId());

        ServiceIntegration existing = findOrThrow(command.integrationId());

        ServiceIntegration updated = existing.toBuilder()

                // Core
                .integrationType(command.integrationType())
                .baseUrl(command.baseUrl())
                .apiVersion(command.apiVersion())
                .timeoutSeconds(command.timeoutSeconds())
                .contentType(command.contentType())
                .description(command.description())

                // Authentication
                .apiKey(command.apiKey())
                .apiSecret(command.apiSecret())
                .clientId(command.clientId())
                .clientSecret(command.clientSecret())
                .authType(command.authType())
                .tokenUrl(command.tokenUrl())
                .username(command.username())
                .password(command.password())
                .scope(command.scope())
                .audience(command.audience())

                // Runtime
                .idempotencyEnabled(command.idempotencyEnabled())
                .circuitBreakerEnabled(command.circuitBreakerEnabled())
                .rateLimit(command.rateLimit())
                .cacheTtlSeconds(command.cacheTtlSeconds())

                // HTTP
                .httpMethod(command.httpMethod())
                .destinationPath(command.destinationPath())
                .payloadTemplate(command.payloadTemplate())
                .headersJson(command.headersJson())

                // Webhook
                .webhookUrl(command.webhookUrl())
                .webhookSecret(command.webhookSecret())

                .build();

        return repository.save(updated);
    }

    @Override
    @Transactional
    public ServiceIntegration toggle(UUID integrationId) {

        log.info("Toggling service integration id={}", integrationId);

        ServiceIntegration existing = findOrThrow(integrationId);

        return repository.save(existing.toggleEnabled());
    }


    private ServiceIntegration findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() ->
                        new ServiceIntegrationNotFoundException(
                                "Integration not found: " + id));
    }

    // ---------------------------------------------------------------------
// Read
// ---------------------------------------------------------------------
    @Override
    @Transactional(readOnly = true)
    public ServiceIntegration getById(UUID integrationId) {

        log.info("Retrieving service integration id={}", integrationId);

        return findOrThrow(integrationId);
    }

    }