package com.ethiopiaone.integration.customwf.infrastructure.web.controller;

import com.ethiopiaone.integration.application.service.workflow.WorkflowBindingService;
import com.ethiopiaone.integration.customwf.application.service.WfPackageService;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageArtifacts;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageFormDraft;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageLockConflictException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageValidationFailedException;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
import java.util.UUID;

/**
 * Authoring and publishing a workflow package: the BPMN plus the DMN graphs it
 * depends on, as one versioned bundle.
 *
 * <p>Not under {@code /api/v1/custom-workflows}, which
 * {@code SecurityConfig} marks {@code permitAll()} for the modeler's benefit.
 * Until Oct 2025 this controller carried
 * {@code @PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")} like the other
 * administrative controllers. That is now gone, for the same reason the modeler
 * has no login: a SUPER_ADMIN gate on an endpoint only the modeler needs to
 * reach can never be passed from that tool, so it locked the workflow out of
 * the very feature it gates. {@code SecurityConfig} now matches
 * {@code /api/v1/packages/**} with {@code permitAll()}. The citizen-facing read
 * path stays JWT-protected - only the modeler's authoring endpoints were
 * opened.</p>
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
    private final WorkflowBindingService bindingService;
    private final ObjectMapper objectMapper;

    /**
     * Uploads a BPMN plus its DMN and form documents and creates a DRAFT
     * package.
     *
     * <p>Returns 201 and a DRAFT row. Nothing is live yet: the models are stored
     * and versioned, and only {@code /publish} decides whether the version can be
     * routed to — publishing also promotes the attached forms (V45).</p>
     *
     * <p>The {@code dmn} parts are optional: a package may be BPMN-only, or
     * BPMN plus forms, with no decision graph at all. {@code createDraft}
     * tolerates an empty decision list, and a {@code businessRuleTask} that
     * names a decision with no attached graph is surfaced by {@code /validate}
     * as {@code DECISION_NOT_ATTACHED} rather than rejected here. {@code form}
     * parts are optional too, each a JSON {@link PackageFormDraft} document,
     * repeated once per form.</p>
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PackageResponse> create(
            @RequestPart("bpmn") MultipartFile bpmn,
            @RequestPart(value = "dmn", required = false) List<MultipartFile> dmns,
            @RequestPart(value = "form", required = false) List<MultipartFile> forms,
            @RequestParam(value = "packageKey", required = false) String packageKey,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "serviceCatalogId", required = false) UUID serviceCatalogId
    ) throws IOException {

        if (bpmn == null || bpmn.isEmpty()) {
            throw new CustomWorkflowException("A non-empty 'bpmn' part is required");
        }
        List<String> dmnXmls = readAll(dmns, "dmn");
        List<PackageFormDraft> formDrafts = readForms(forms);
        String key = packageKey != null && !packageKey.isBlank()
                ? packageKey
                : filenameOf(bpmn, "package.bpmn");
        log.info("Creating DRAFT package '{}' from '{}' with {} DMN part(s), {} form part(s), service {}",
                key, bpmn.getOriginalFilename(), dmnXmls.size(), formDrafts.size(), serviceCatalogId);

        WfPackage created = packageService.createDraft(key, name, read(bpmn, "bpmn"), dmnXmls, formDrafts,
                serviceCatalogId);
        return ResponseEntity.status(HttpStatus.CREATED).body(PackageResponse.of(created));
    }

    /**
     * Saves an existing DRAFT in place — the modeler's "Save Draft"/"Save All"
     * on a service-bound workflow. Same multipart shape as {@link #create}, plus
     * {@code expectedLockVersion}: a stale value is a 409, not an overwrite.
     */
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PackageResponse> update(
            @PathVariable Long id,
            @RequestPart("bpmn") MultipartFile bpmn,
            @RequestPart(value = "dmn", required = false) List<MultipartFile> dmns,
            @RequestPart(value = "form", required = false) List<MultipartFile> forms,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "expectedLockVersion") long expectedLockVersion
    ) throws IOException {

        if (bpmn == null || bpmn.isEmpty()) {
            throw new CustomWorkflowException("A non-empty 'bpmn' part is required");
        }
        List<String> dmnXmls = readAll(dmns, "dmn");
        List<PackageFormDraft> formDrafts = readForms(forms);
        log.info("Saving DRAFT package {} in place ({} DMN, {} form part(s), expected lock {})",
                id, dmnXmls.size(), formDrafts.size(), expectedLockVersion);

        WfPackage saved = packageService.updateDraft(id, name, read(bpmn, "bpmn"), dmnXmls, formDrafts,
                expectedLockVersion);
        return ResponseEntity.ok(PackageResponse.of(saved));
    }

    /** The package row itself (metadata only), for reloading a draft into the editor. */
    @GetMapping("/{id}")
    public ResponseEntity<PackageResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(PackageResponse.of(packageService.get(id)));
    }

    /**
     * Every package on the server (metadata only) — the list the modeler's
     * "Open Package from Server…" picker shows. Newest first by package key then
     * version, so a superseded version is filed under the one that replaced it.
     */
    @GetMapping
    public ResponseEntity<List<PackageResponse>> list() {
        return ResponseEntity.ok(packageService.list().stream()
                .sorted(java.util.Comparator
                        .comparing(WfPackage::packageKey)
                        .thenComparing(WfPackage::version, java.util.Comparator.reverseOrder()))
                .map(PackageResponse::of)
                .toList());
    }

    /**
     * The package row plus its BPMN, DMN and Form payloads, to reopen it in the
     * editor — the read behind the modeler's "Open Package from Server…".
     *
     * <p>{@code descriptor} is the runtime projection; this is the authoring
     * round-trip, so a reopened package can be edited and saved back verbatim.</p>
     */
    @GetMapping("/{id}/artifacts")
    public ResponseEntity<PackageArtifacts> artifacts(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.artifacts(id));
    }

    /**
     * Forks a new DRAFT version of a PUBLISHED (or RETIRED) package — the save
     * path the modeler uses after opening one, since {@link #update} cannot edit
     * a non-DRAFT in place. Same multipart shape as {@link #create}; the new row
     * keeps the source's package key and service, and takes the next version.
     */
    @PostMapping(value = "/{id}/new-version", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PackageResponse> createVersion(
            @PathVariable Long id,
            @RequestPart("bpmn") MultipartFile bpmn,
            @RequestPart(value = "dmn", required = false) List<MultipartFile> dmns,
            @RequestPart(value = "form", required = false) List<MultipartFile> forms,
            @RequestParam(value = "name", required = false) String name
    ) throws IOException {

        if (bpmn == null || bpmn.isEmpty()) {
            throw new CustomWorkflowException("A non-empty 'bpmn' part is required");
        }
        List<String> dmnXmls = readAll(dmns, "dmn");
        List<PackageFormDraft> formDrafts = readForms(forms);
        log.info("Forking a new DRAFT version of package {} ({} DMN, {} form part(s))",
                id, dmnXmls.size(), formDrafts.size());

        WfPackage created = packageService.createVersionDraft(id, name, read(bpmn, "bpmn"),
                dmnXmls, formDrafts);
        return ResponseEntity.status(HttpStatus.CREATED).body(PackageResponse.of(created));
    }

    /**
     * Every catalog service that already has a live (DRAFT or PUBLISHED)
     * workflow. The New → Workflow dialog reads this to exclude (show disabled
     * with a hint) services that already own one, so a second workflow for a
     * service is not offered where the database would refuse it.
     */
    @GetMapping("/active-services")
    public ResponseEntity<List<ActiveServiceResponse>> activeServices() {
        List<ActiveServiceResponse> active = packageService.listActive().stream()
                .filter(pkg -> pkg.serviceCatalogId() != null)
                .map(pkg -> new ActiveServiceResponse(
                        pkg.serviceCatalogId().toString(), pkg.id(), pkg.packageKey(), pkg.status().name()))
                .toList();
        return ResponseEntity.ok(active);
    }

    /** The recomputed descriptor: tasks, roles, topics, decision references. */
    @GetMapping("/{id}/descriptor")
    public ResponseEntity<PackageDescriptor> descriptor(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.descriptor(id));
    }

    /**
     * Runs the checks and returns the report. Always 200 when the package
     * exists — a report full of errors is a successful answer to "is this
     * publishable", not a failed request.
     */
    @PostMapping("/{id}/validate")
    public ResponseEntity<ValidationReport> validate(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.validate(id));
    }

    /**
     * Publishes the package. 422 with the full report when errors remain, and
     * the package's status is untouched in that case.
     */
    @PostMapping("/{id}/publish")
    public ResponseEntity<PackageResponse> publish(@PathVariable Long id) {
        WfPackage published = packageService.publish(id);
        return ResponseEntity.ok(PackageResponse.of(published));
    }

    /**
     * Binds the published package to a catalog service (P3) — the answer to
     * the modeler's "Bind to service?" prompt after a successful publish.
     *
     * <p>Writes {@code service_workflow_binding.package_id = {id}} and
     * {@code bpmn_process_id = <package definition key>} on the service's
     * row, which is what makes {@code FormSchemaService.resolveFromDb}'s
     * package-scoped path and custom-engine routing fire. Binding is
     * skippable (D5): the endpoint only stores what it is given and nothing
     * in the deploy flow forces a call.</p>
     *
     * <p>Error mapping stays on this controller's existing convention — 400
     * through {@link CustomWorkflowException} for an unknown package, a
     * package that is not PUBLISHED (a DRAFT binding could never resolve, a
     * RETIRED one points at superseded models), an unknown or missing
     * {@code serviceId}. The response is the stored binding row, so the
     * caller can see exactly what was written.</p>
     */
    @PostMapping("/{id}/service-binding")
    public ResponseEntity<ServiceWorkflowBinding> serviceBinding(
            @PathVariable Long id,
            @Valid @RequestBody ServiceBindingRequest request
    ) {
        if (request == null || request.serviceId() == null) {
            throw new CustomWorkflowException("serviceId is required; a package binds to one"
                    + " catalog service (body: {\"serviceId\": \"<UUID>\"})");
        }
        WfPackage pkg = packageService.get(id);
        if (pkg.status() != WfPackageStatus.PUBLISHED) {
            throw new CustomWorkflowException("Package " + id + " is " + pkg.status().name()
                    + "; only a PUBLISHED package can be bound to a service — publish it first"
                    + " (binding is the step after publish, and a binding to a non-published"
                    + " package could never resolve at runtime)");
        }
        String definitionKey = packageService.definitionKey(id);
        log.info("Binding package {} ('{}' v{}) to service {} via definition key '{}'",
                id, pkg.packageKey(), pkg.version(), request.serviceId(), definitionKey);
        ServiceWorkflowBinding binding = bindingService.bindPackage(request.serviceId(), id, definitionKey);
        return ResponseEntity.ok(binding);
    }

    /**
     * Creates or replaces the package's DMN input bindings in one call. The body
     * is the complete set, so a binding left out of it is deleted.
     */
    @PostMapping("/{id}/bindings")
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

    private static List<String> readAll(List<MultipartFile> files, String part) throws IOException {
        if (files == null) {
            return List.of();
        }
        List<String> xmls = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                xmls.add(read(file, part));
            }
        }
        return xmls;
    }

    /**
     * Parses the optional {@code form} parts, one JSON
     * {@link PackageFormDraft} document each. A malformed document is a 400
     * naming the part's filename, not a Jackson mapping exception on the way to
     * a 500.
     */
    private List<PackageFormDraft> readForms(List<MultipartFile> files) throws IOException {
        if (files == null) {
            return List.of();
        }
        List<PackageFormDraft> drafts = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            try {
                drafts.add(objectMapper.readValue(file.getBytes(), PackageFormDraft.class));
            } catch (JsonProcessingException e) {
                throw new CustomWorkflowException("form part '" + filenameOf(file, "form.json")
                        + "' is not a valid form document: " + e.getOriginalMessage());
            }
        }
        return drafts;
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

    @ExceptionHandler(PackageLockConflictException.class)
    public ResponseEntity<LockConflictResponse> handleLockConflict(PackageLockConflictException e) {
        // 409: the request is well-formed, but the client's copy is stale.
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new LockConflictResponse(
                e.getMessage(), e.getPackageId(), e.getExpectedLockVersion(), e.getActualLockVersion()));
    }

    @ExceptionHandler(CustomWorkflowException.class)
    public ResponseEntity<Map<String, String>> handleCustomWorkflow(CustomWorkflowException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    /**
     * The modeler's "Bind to service?" answer: the catalog service this
     * package should route. Validated as a UUID by Jackson and — in the real
     * container — {@code @NotNull} through the global 400 for
     * {@code MethodArgumentNotValidException}; the controller re-checks so the
     * rule also holds where no bean validator is wired.
     */
    public record ServiceBindingRequest(@NotNull UUID serviceId) {
    }

    /** The package row as the write API returns it. */
    public record PackageResponse(
            Long id,
            String packageKey,
            String name,
            Integer version,
            String status,
            Long definitionId,
            String serviceCatalogId,
            String publishedAt,
            long lockVersion
    ) {

        static PackageResponse of(WfPackage pkg) {
            return new PackageResponse(pkg.id(), pkg.packageKey(), pkg.name(), pkg.version(),
                    pkg.status().name(), pkg.definitionId(),
                    pkg.serviceCatalogId() == null ? null : pkg.serviceCatalogId().toString(),
                    pkg.publishedAt() == null ? null : pkg.publishedAt().toString(),
                    pkg.lockVersion());
        }
    }

    /** One service that already owns a live workflow (GET /packages/active-services). */
    public record ActiveServiceResponse(
            String serviceId,
            Long packageId,
            String packageKey,
            String status
    ) {
    }

    /** 409 body: the current lock version, so the editor can offer to reload. */
    public record LockConflictResponse(String error, Long packageId, long expectedLockVersion,
                                       long actualLockVersion) {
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
