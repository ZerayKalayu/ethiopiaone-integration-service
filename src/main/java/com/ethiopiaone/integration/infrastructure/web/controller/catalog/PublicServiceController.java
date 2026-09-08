package com.ethiopiaone.integration.infrastructure.web.controller.catalog;

import com.ethiopiaone.integration.application.service.catalog.PublicServiceService;
import com.ethiopiaone.integration.domain.model.PublicService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/catalog/services")
@RequiredArgsConstructor
public class PublicServiceController {

    private final PublicServiceService service;

    @PostMapping
    public ResponseEntity<PublicService> create(@RequestBody ServiceRequest req) {
        log.info("Creating service '{}' under category {} org {}", req.name(), req.categoryId(), req.orgId());
        PublicService created = service.create(
                req.categoryId(), req.orgId(), req.code(), req.name(), req.description(),
                req.status(), req.bpmnProcessId(), req.defaultCost(),
                req.defaultProcessingDays(), req.requiresDocuments(), req.online());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<PublicService>> list(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Boolean active) {
        List<PublicService> result;
        if (active != null && Boolean.TRUE.equals(active) && categoryId != null) {
            result = service.listActiveByCategory(categoryId);
        } else if (categoryId != null) {
            result = service.listByCategory(categoryId);
        } else {
            result = service.list();
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicService> get(@PathVariable UUID id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PublicService> update(@PathVariable UUID id, @RequestBody ServiceRequest req) {
        PublicService updated = service.update(
                id, req.categoryId(), req.orgId(), req.code(), req.name(), req.description(),
                req.status(), req.bpmnProcessId(), req.defaultCost(),
                req.defaultProcessingDays(), req.requiresDocuments(), req.online());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record ServiceRequest(
            @NotNull UUID categoryId,
            @NotNull UUID orgId,
            @NotBlank String code,
            @NotBlank String name,
            String description,
            String status,
            String bpmnProcessId,
            BigDecimal defaultCost,
            Integer defaultProcessingDays,
            Boolean requiresDocuments,
            Boolean online
    ) {
    }
}
