package com.ethiopiaone.integration.infrastructure.web.controller.catalog;

import com.ethiopiaone.integration.application.service.catalog.PublicServiceCategoryService;
import com.ethiopiaone.integration.application.service.catalog.PublicServiceService;
import com.ethiopiaone.integration.application.service.workflow.FormSchemaService;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.domain.model.PublicService;
import com.ethiopiaone.integration.domain.model.PublicServiceCategory;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import com.ethiopiaone.integration.infrastructure.web.dto.catalog.ServiceFormSchemaResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/catalog/services")
@RequiredArgsConstructor
public class PublicServiceController {

    private final PublicServiceService service;
    private final PublicServiceCategoryService categoryService;
    private final FormSchemaService formSchemaService;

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

    /**
     * Returns the dynamic form schema for a catalog service, optionally
     * narrowed to a service type (canonical code, e.g. {@code NEW}). Resolution
     * is keyed on the bound BPMN process id; services without a configured
     * schema return {@code configured=false} with empty fields.
     */
    @GetMapping("/{id}/form-schema")
    public ResponseEntity<?> formSchema(
            @PathVariable UUID id,
            @RequestParam(required = false) String type
    ) {
        PublicService svc = service.get(id);
        String categoryName = null;
        if (svc.getCategoryId() != null) {
            try {
                PublicServiceCategory category = categoryService.get(svc.getCategoryId());
                categoryName = category.getName();
            } catch (RuntimeException ignored) {
                // category lookup is best-effort; schema resolution also works
                // via bpmnProcessId below
            }
        }

        Optional<FormSchema> schema = formSchemaService.resolveFor(
                svc.getBpmnProcessId(), svc.getId(),
                categoryName != null ? categoryName : svc.getName(), type);

        // P4: the raw PUBLISHED package form rides along so the citizen /apply
        // page can render it losslessly with form-js; `fields` alone stays the
        // fallback (YAML-configured services never produce a raw document).
        Optional<FormDefinition> publishedForm = formSchemaService.resolvePublishedForm(svc.getId(), type);

        List<ServiceFormSchemaResponse.Field> fields = schema
                .map(s -> s.getFields().stream()
                        .map(PublicServiceController::toField)
                        .toList())
                .orElse(List.of());
        // A form-js `components` document flattens to zero fields but is still
        // perfectly renderable, so a raw hit alone also means "configured".
        boolean configured = schema.map(s -> !s.getFields().isEmpty()).orElse(false)
                || publishedForm.isPresent();

        // A service bound to a package but with no published form is not
        // renderable: surface a clear 404 with the message /apply shows, instead
        // of an empty configured=false that the page would render as a blank form.
        if (!configured) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .header("Cache-Control", "no-store, no-cache, must-revalidate")
                    .body(java.util.Map.of("error", "No published form for this service type"));
        }

        return ResponseEntity.ok()
                .header("Cache-Control", "no-store, no-cache, must-revalidate")
                .body(new ServiceFormSchemaResponse(
                svc.getId(), categoryName, svc.getBpmnProcessId(), type,
                publishedForm.map(FormDefinition::title)
                        .or(() -> schema.map(FormSchema::getTitle))
                        .orElse(null),
                configured, fields,
                publishedForm.map(FormDefinition::fields).orElse(null),
                publishedForm.map(FormDefinition::formKey).orElse(null),
                publishedForm.map(FormDefinition::version).orElse(null),
                publishedForm.map(f -> f.status().name()).orElse(null)));
    }

    private static ServiceFormSchemaResponse.Field toField(FormFieldDefinition f) {
        return new ServiceFormSchemaResponse.Field(
                f.getKey(),
                f.getLabel(),
                f.getType().name(),
                f.isRequired(),
                f.getAllowedValues(),
                f.getMin(),
                f.getMax(),
                f.getMaxLength());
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
