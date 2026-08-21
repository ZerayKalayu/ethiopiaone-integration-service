// infrastructure/web/controller/CitizenProfileController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.in.citizen.*;
import com.ethiopiaone.integration.infrastructure.security.CurrentUser;
import com.ethiopiaone.integration.infrastructure.web.dto.citizen.*;
import com.ethiopiaone.integration.infrastructure.web.mapper.CitizenProfileWebMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/citizens")
@RequiredArgsConstructor
public class CitizenProfileController {

    private final CreateCitizenProfileUseCase createUseCase;
    private final UpdateCitizenProfileUseCase updateUseCase;
    private final GetCitizenProfileUseCase    getUseCase;
    private final CitizenProfileWebMapper     mapper;

    @PostMapping
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<CitizenProfileResponse> create(
            @Valid @RequestBody CreateCitizenProfileRequest request,
            @CurrentUser String keycloakUserId
    ) {
        var command = new CreateCitizenProfileUseCase.Command(
                keycloakUserId,
                request.fullName(),
                request.nationalId(),
                request.phoneNumber(),
                request.email(),
                request.region(),
                request.city(),
                request.subcity(),
                request.dateOfBirth()
        );
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(mapper.toResponse(createUseCase.create(command)));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<CitizenProfileResponse> getOwn(
            @CurrentUser String keycloakUserId
    ) {
        return ResponseEntity.ok(
                mapper.toResponse(getUseCase.getByKeycloakUserId(keycloakUserId))
        );
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<CitizenProfileResponse> update(
            @Valid @RequestBody UpdateCitizenProfileRequest request,
            @CurrentUser String keycloakUserId
    ) {
        var command = new UpdateCitizenProfileUseCase.Command(
                keycloakUserId,
                request.fullName(),
                request.phoneNumber(),
                request.region(),
                request.city(),
                request.subcity()
        );
        return ResponseEntity.ok(
                mapper.toResponse(updateUseCase.update(command))
        );
    }
}