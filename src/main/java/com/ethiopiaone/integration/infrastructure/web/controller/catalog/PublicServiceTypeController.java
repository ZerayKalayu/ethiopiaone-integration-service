package com.ethiopiaone.integration.infrastructure.web.controller.catalog;

import com.ethiopiaone.integration.application.service.catalog.PublicServiceTypeService;
import com.ethiopiaone.integration.domain.model.PublicServiceType;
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
@RequestMapping("/api/v1/catalog/service-types")
@RequiredArgsConstructor
public class PublicServiceTypeController {

    private final PublicServiceTypeService service;

    @PostMapping
    public ResponseEntity<PublicServiceType> create(@RequestBody TypeRequest req) {
        log.info("Creating service type '{}' for service {}", req.displayName(), req.serviceId());
        PublicServiceType created = service.create(
                req.serviceId(), req.typeCode(), req.displayName(),
                req.cost(), req.processingDays(), req.active());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<PublicServiceType>> list(@RequestParam(required = false) UUID serviceId) {
        List<PublicServiceType> result =
                serviceId != null ? service.listByService(serviceId) : service.list();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicServiceType> get(@PathVariable UUID id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PublicServiceType> update(@PathVariable UUID id, @RequestBody TypeRequest req) {
        PublicServiceType updated = service.update(
                id, req.typeCode(), req.displayName(), req.cost(), req.processingDays(), req.active());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record TypeRequest(
            @NotNull UUID serviceId,
            @NotBlank String typeCode,
            @NotBlank String displayName,
            BigDecimal cost,
            Integer processingDays,
            Boolean active
    ) {
    }
}
