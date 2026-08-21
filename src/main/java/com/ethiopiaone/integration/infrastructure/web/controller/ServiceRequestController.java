// infrastructure/web/controller/ServiceRequestController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.in.request.*;
import com.ethiopiaone.integration.infrastructure.security.CurrentUser;
import com.ethiopiaone.integration.infrastructure.web.dto.request.*;
import com.ethiopiaone.integration.infrastructure.web.mapper.ServiceRequestWebMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/service-requests")
@RequiredArgsConstructor
public class ServiceRequestController {

    private final SubmitServiceRequestUseCase        submitUseCase;
    private final GetServiceRequestUseCase           getUseCase;
    private final ListCitizenServiceRequestsUseCase  listUseCase;
    private final CancelServiceRequestUseCase        cancelUseCase;
    private final ServiceRequestWebMapper            mapper;

    @PostMapping
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<ServiceRequestResponse> submit(
            @Valid @RequestBody SubmitServiceRequestRequest request,
            @CurrentUser String keycloakUserId
    ) {
        var command = new SubmitServiceRequestUseCase.Command(
                keycloakUserId,
                request.serviceId(),
                request.submissionPayload()
        );
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(mapper.toResponse(submitUseCase.submit(command)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<ServiceRequestResponse> getById(
            @PathVariable UUID id,
            @CurrentUser String keycloakUserId
    ) {
        return ResponseEntity.ok(
                mapper.toResponse(getUseCase.getById(id, keycloakUserId))
        );
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<List<ServiceRequestSummaryResponse>> listOwn(
            @CurrentUser String keycloakUserId
    ) {
        return ResponseEntity.ok(
                listUseCase.listForCitizen(keycloakUserId)
                        .stream()
                        .map(mapper::toSummaryResponse)
                        .toList()
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<ServiceRequestResponse> cancel(
            @PathVariable UUID id,
            @Valid @RequestBody CancelServiceRequestRequest request,
            @CurrentUser String keycloakUserId
    ) {
        var command = new CancelServiceRequestUseCase.Command(
                id,
                keycloakUserId,
                request.reason()
        );
        return ResponseEntity.ok(
                mapper.toResponse(cancelUseCase.cancel(command))
        );
    }
}