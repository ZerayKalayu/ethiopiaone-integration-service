// infrastructure/web/controller/AgencyController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.in.agency.*;
import com.ethiopiaone.integration.infrastructure.security.CurrentUser;
import com.ethiopiaone.integration.infrastructure.web.dto.agency.*;
import com.ethiopiaone.integration.infrastructure.web.mapper.ServiceRequestWebMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/agency/requests")
@RequiredArgsConstructor
public class AgencyController {

    private final ReviewServiceRequestUseCase  reviewUseCase;
    private final ApproveServiceRequestUseCase approveUseCase;
    private final RejectServiceRequestUseCase  rejectUseCase;
    private final ServiceRequestWebMapper      mapper;

    @GetMapping
    @PreAuthorize("hasRole('AGENCY_OFFICER')")
    public ResponseEntity<List<AgencyRequestSummaryResponse>> listPending() {
        return ResponseEntity.ok(
                reviewUseCase.listPendingReview()
                        .stream()
                        .map(mapper::toAgencySummaryResponse)
                        .toList()
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('AGENCY_OFFICER')")
    public ResponseEntity<AgencyRequestDetailResponse> getDetail(
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(
                mapper.toAgencyDetailResponse(reviewUseCase.getForReview(id))
        );
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('AGENCY_OFFICER')")
    public ResponseEntity<AgencyRequestDetailResponse> approve(
            @PathVariable UUID id,
            @Valid @RequestBody ApproveRequestBody body,
            @CurrentUser String keycloakUserId
    ) {
        var command = new ApproveServiceRequestUseCase.Command(
                id,
                keycloakUserId,
                body.agencyResponse(),
                body.estimatedCompletionDate(),
                body.note()
        );
        return ResponseEntity.ok(
                mapper.toAgencyDetailResponse(approveUseCase.approve(command))
        );
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('AGENCY_OFFICER')")
    public ResponseEntity<AgencyRequestDetailResponse> reject(
            @PathVariable UUID id,
            @Valid @RequestBody RejectRequestBody body,
            @CurrentUser String keycloakUserId
    ) {
        var command = new RejectServiceRequestUseCase.Command(
                id,
                keycloakUserId,
                body.rejectionReason()
        );
        return ResponseEntity.ok(
                mapper.toAgencyDetailResponse(rejectUseCase.reject(command))
        );
    }
}