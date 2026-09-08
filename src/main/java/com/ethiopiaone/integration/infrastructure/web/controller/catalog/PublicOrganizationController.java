package com.ethiopiaone.integration.infrastructure.web.controller.catalog;

import com.ethiopiaone.integration.application.service.catalog.PublicOrganizationService;
import com.ethiopiaone.integration.domain.model.PublicOrganization;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/catalog/organizations")
@RequiredArgsConstructor
public class PublicOrganizationController {

    private final PublicOrganizationService service;

    @PostMapping
    public ResponseEntity<PublicOrganization> create(@RequestBody OrganizationRequest req) {
        log.info("Creating organization '{}'", req.name());
        PublicOrganization created = service.create(req.code(), req.name(), req.description(), req.active());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<PublicOrganization>> list() {
        return ResponseEntity.ok(service.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicOrganization> get(@PathVariable UUID id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PublicOrganization> update(@PathVariable UUID id, @RequestBody OrganizationRequest req) {
        log.info("Updating organization '{}'", id);
        PublicOrganization updated = service.update(id, req.code(), req.name(), req.description(), req.active());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record OrganizationRequest(
            @NotBlank String code,
            @NotBlank String name,
            String description,
            Boolean active
    ) {
    }
}
