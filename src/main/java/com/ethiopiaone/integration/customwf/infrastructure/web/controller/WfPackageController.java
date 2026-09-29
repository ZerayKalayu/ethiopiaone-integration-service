package com.ethiopiaone.integration.customwf.infrastructure.web.controller;

import com.ethiopiaone.integration.customwf.application.service.WfPackageService;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageValidationFailedException;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Authoring and publishing a workflow package: the BPMN plus the DMN graphs it
 * depends on, as one versioned bundle.
 *
 * <p>Not under {@code /api/v1/custom-workflows}, which
 * {@code SecurityConfig} marks {@code permitAll()} for the modeler's benefit.
 * Everything here writes state that a citizen's running application will
 * eventually be routed through, so it takes the same JWT + role annotations as
 * the other administrative controllers
 * ({@code @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")}, as on
 * {@code ServiceIntegrationController} and {@code ApiKeyController}).</p>
 *
 * <p>Upload is multipart, matching {@code WorkflowDeploymentController}'s
 * {@code @RequestPart} + {@code MULTIPART_FORM_DATA_VALUE} shape, because a
 * package is by definition a set of files. The BPMN goes in {@code bpmn} and at
 * least one DMN in {@code dmn}, repeated once per graph.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/packages")
@RequiredArgsConstructor
public class WfPackageController {

    private final WfPackageService packageService;

    /**
     * Uploads a BPMN plus its DMN documents and creates a DRAFT package.
     *
     * <p>Returns 201 and a DRAFT row. Nothing is live yet: the models are stored
     * and versioned, and only {@code /publish} decides whether the version can be
     * routed to.</p>
     *
     * <p>At least one {@code dmn} part is required here even though
     * {@code createDraft} tolerates none: a package is the BPMN together with the
     * decisions it calls, and accepting an empty upload would defer the failure to
     * {@code /validate}, where it reads as a decision the author forgot rather
     * than a file they never sent.</p>
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<PackageResponse> create(
            @RequestPart("bpmn") MultipartFile bpmn,
            @RequestPart("dmn") List<MultipartFile> dmns,
            @RequestParam(value = "packageKey", required = false) String packageKey,
            @RequestParam(value = "name", required = false) String name
    ) throws IOException {

        if (bpmn == null || bpmn.isEmpty()) {
            throw new CustomWorkflowException("A non-empty 'bpmn' part is required");
        }
        List<String> dmnXmls = readAll(dmns);
        if (dmnXmls.isEmpty()) {
            throw new CustomWorkflowException("A package needs at least one non-empty 'dmn' part; "
                    + "repeat the part once per decision graph");
        }
        String key = packageKey != null && !packageKey.isBlank()
                ? packageKey
                : filenameOf(bpmn, "package.bpmn");
        log.info("Creating DRAFT package '{}' from '{}' with {} DMN part(s)",
                key, bpmn.getOriginalFilename(), dmnXmls.size());

        WfPackage created = packageService.createDraft(key, name, read(bpmn, "bpmn"), dmnXmls);
        return ResponseEntity.status(HttpStatus.CREATED).body(PackageResponse.of(created));
    }

    /** The recomputed descriptor: tasks, roles, topics, decision references. */
    @GetMapping("/{id}/descriptor")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<PackageDescriptor> descriptor(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.descriptor(id));
    }

    /**
     * Runs the checks and returns the report. Always 200 when the package
     * exists — a report full of errors is a successful answer to "is this
     * publishable", not a failed request.
     */
    @PostMapping("/{id}/validate")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<ValidationReport> validate(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.validate(id));
    }

    /**
     * Publishes the package. 422 with the full report when errors remain, and
     * the package's status is untouched in that case.
     */
    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<PackageResponse> publish(@PathVariable Long id) {
        WfPackage published = packageService.publish(id);
        return ResponseEntity.ok(PackageResponse.of(published));
    }

    /**
     * Creates or replaces the package's DMN input bindings in one call. The body
     * is the complete set, so a binding left out of it is deleted.
     */
    @PostMapping("/{id}/bindings")
    @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")
    public ResponseEntity<BindingsResponse> bindings(
            @PathVariable Long id,
            @Valid @RequestBody BindingsRequest request
    ) {
        List<WfDmnInputBinding> rows = new ArrayList<>();
        for (BindingRequest row : request.bindings()) {
            rows.add(new WfDmnInputBinding(null, id, row.decisionId(), row.inputName(), row.source(),
                    row.formFieldKey(), row.derivedFrom(), row.derivedMap(), row.constantValue()));
        }
        List<WfDmnInputBinding> saved = packageService.replaceBindings(id, rows);
        return ResponseEntity.ok(new BindingsResponse(saved.size(),
                saved.stream().map(BindingsResponse::row).toList()));
    }

    private static String read(MultipartFile file, String part) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new CustomWorkflowException("'" + part + "' part is empty");
        }
        return new String(file.getBytes(), StandardCharsets.UTF_8);
    }

    private static List<String> readAll(List<MultipartFile> files) throws IOException {
        if (files == null) {
            return List.of();
        }
        List<String> xmls = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                xmls.add(read(file, "dmn"));
            }
        }
        return xmls;
    }

    private static String filenameOf(MultipartFile file, String fallback) {
        String name = file.getOriginalFilename();
        return name == null || name.isBlank() ? fallback : name;
    }

    @ExceptionHandler(PackageValidationFailedException.class)
    public ResponseEntity<ValidationReport> handleValidationFailure(PackageValidationFailedException e) {
        // 422: the request was well-formed, the entity is not acceptable. The
        // report is the body, so the caller does not have to re-derive it.
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(e.getReport());
    }

    @ExceptionHandler(CustomWorkflowException.class)
    public ResponseEntity<Map<String, String>> handleCustomWorkflow(CustomWorkflowException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    /** The package row as the write API returns it. */
    public record PackageResponse(
            Long id,
            String packageKey,
            String name,
            Integer version,
            String status,
            Long definitionId,
            String publishedAt
    ) {

        static PackageResponse of(WfPackage pkg) {
            return new PackageResponse(pkg.id(), pkg.packageKey(), pkg.name(), pkg.version(),
                    pkg.status().name(), pkg.definitionId(),
                    pkg.publishedAt() == null ? null : pkg.publishedAt().toString());
        }
    }

    /**
     * The bindings to set. {@code derivedMap} and {@code constantValue} are
     * {@link Map} because the columns are JSONB objects; a CONSTANT whose value
     * is a bare number or string is still written as
     * {@code {"value": 33000}}-style JSON, which is what the column type is.
     */
    public record BindingsRequest(List<@Valid BindingRequest> bindings) {
    }

    public record BindingRequest(
            String decisionId,
            String inputName,
            WfDmnInputBindingSource source,
            String formFieldKey,
            String derivedFrom,
            Map<String, Object> derivedMap,
            Map<String, Object> constantValue
    ) {
    }

    public record BindingsResponse(int count, List<Map<String, Object>> bindings) {

        static Map<String, Object> row(WfDmnInputBinding b) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", b.id());
            map.put("decisionId", b.decisionId());
            map.put("inputName", b.inputName());
            map.put("source", b.source() == null ? null : b.source().name());
            map.put("formFieldKey", b.formFieldKey());
            map.put("derivedFrom", b.derivedFrom());
            map.put("derivedMap", b.derivedMap());
            map.put("constantValue", b.constantValue());
            return map;
        }
    }
}
