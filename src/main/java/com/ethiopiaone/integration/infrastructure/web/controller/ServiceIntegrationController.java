package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.in.integration.*;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.infrastructure.web.dto.integration.*;
import com.ethiopiaone.integration.infrastructure.web.mapper.ServiceIntegrationWebMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/integrations") // service-integrations
@RequiredArgsConstructor
public class ServiceIntegrationController {

    private final CreateServiceIntegrationUseCase createUseCase;
    private final GetServiceIntegrationByIdUseCase getServiceIntegrationByIdUseCase;
    private final UpdateServiceIntegrationUseCase updateUseCase;
    private final EnableDisableIntegrationUseCase toggleUseCase;
    private final TestIntegrationConnectionUseCase testUseCase;
    private final ServiceIntegrationWebMapper mapper;

    @PostMapping
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<ServiceIntegrationResponse> create(
            @Valid @RequestBody CreateServiceIntegrationRequest request
    ) {

        var command = mapper.toCreateCommand(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(mapper.toResponse(createUseCase.create(command)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<List<ServiceIntegrationResponse>> listAll() {

        // TODO: Introduce GetAllServiceIntegrationsUseCase
        return ResponseEntity.ok(List.of());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<ServiceIntegrationResponse> getById(
            @PathVariable UUID id
    ) {

        ServiceIntegration integration =
                getServiceIntegrationByIdUseCase.getById(id);

        return ResponseEntity.ok(
                mapper.toResponse(integration)
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<ServiceIntegrationResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateServiceIntegrationRequest request
    ) {

        var command = new UpdateServiceIntegrationUseCase.Command(
                id,
                request.enabled(),
                request.integrationType(),
                request.baseUrl(),
                request.apiVersion(),
                request.timeoutSeconds(),
                request.contentType(),
                request.description(),

                // Authentication
                request.apiKey(),
                request.apiSecret(),
                request.clientId(),
                request.clientSecret(),
                request.authType(),
                request.tokenUrl(),
                request.username(),
                request.password(),
                request.scope(),
                request.audience(),

                // Runtime
                request.idempotencyEnabled(),
                request.circuitBreakerEnabled(),
                request.rateLimit(),
                request.cacheTtlSeconds(),

                // HTTP
                request.httpMethod(),
                request.destinationPath(),
                request.payloadTemplate(),
                request.headersJson(),

                // Webhook
                request.webhookUrl(),
                request.webhookSecret()
        );

        return ResponseEntity.ok(
                mapper.toResponse(updateUseCase.update(command))
        );
    }

    @PatchMapping("/{id}/toggle")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<ServiceIntegrationResponse> toggle(
            @PathVariable UUID id
    ) {

        return ResponseEntity.ok(
                mapper.toResponse(toggleUseCase.toggle(id))
        );
    }

    @PostMapping("/test-connection")
    //@PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')") // ACCESS Denied problem
    public ResponseEntity<TestConnectionResponse> testConnection(

            @Valid @RequestBody ServiceIntegrationApiConnectionRequest request
    ) {


        var command = mapper.toTestConnectionCommand(request);

        var result = testUseCase.test(command);

        return ResponseEntity.ok(mapper.toTestResponse(result));
    }
}