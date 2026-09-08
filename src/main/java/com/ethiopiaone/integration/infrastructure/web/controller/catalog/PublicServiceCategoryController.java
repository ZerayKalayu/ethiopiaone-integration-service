package com.ethiopiaone.integration.infrastructure.web.controller.catalog;

import com.ethiopiaone.integration.application.service.catalog.PublicServiceCategoryService;
import com.ethiopiaone.integration.domain.model.PublicServiceCategory;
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
@RequestMapping("/api/v1/catalog/categories")
@RequiredArgsConstructor
public class PublicServiceCategoryController {

    private final PublicServiceCategoryService service;

    @PostMapping
    public ResponseEntity<PublicServiceCategory> create(@RequestBody CategoryRequest req) {
        log.info("Creating category '{}'", req.name());
        PublicServiceCategory created = service.create(req.code(), req.name(), req.description(), req.active());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<PublicServiceCategory>> list() {
        return ResponseEntity.ok(service.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicServiceCategory> get(@PathVariable UUID id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PublicServiceCategory> update(@PathVariable UUID id, @RequestBody CategoryRequest req) {
        PublicServiceCategory updated = service.update(id, req.code(), req.name(), req.description(), req.active());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record CategoryRequest(
            @NotBlank String code,
            @NotBlank String name,
            String description,
            Boolean active
    ) {
    }
}
