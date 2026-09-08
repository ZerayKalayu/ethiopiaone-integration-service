package com.ethiopiaone.integration.infrastructure.web.controller.catalog;

import com.ethiopiaone.integration.application.service.catalog.PublicServiceDocumentService;
import com.ethiopiaone.integration.domain.model.PublicServiceDocument;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/catalog/documents")
@RequiredArgsConstructor
public class PublicServiceDocumentController {

    private final PublicServiceDocumentService service;

    @PostMapping
    public ResponseEntity<PublicServiceDocument> create(@RequestBody DocumentRequest req) {
        log.info("Creating document '{}' for service type {}", req.documentName(), req.serviceTypeId());
        PublicServiceDocument created = service.create(
                req.serviceTypeId(), req.documentName(), req.documentCode(),
                req.mandatory(), req.maxCount());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<PublicServiceDocument>> list(@RequestParam(required = false) UUID serviceTypeId) {
        List<PublicServiceDocument> result =
                serviceTypeId != null ? service.listByServiceType(serviceTypeId) : service.list();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicServiceDocument> get(@PathVariable UUID id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PublicServiceDocument> update(@PathVariable UUID id, @RequestBody DocumentRequest req) {
        PublicServiceDocument updated = service.update(
                id, req.documentName(), req.documentCode(), req.mandatory(), req.maxCount());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record DocumentRequest(
            @NotNull UUID serviceTypeId,
            @NotBlank String documentName,
            @NotBlank String documentCode,
            Boolean mandatory,
            Integer maxCount
    ) {
    }
}
