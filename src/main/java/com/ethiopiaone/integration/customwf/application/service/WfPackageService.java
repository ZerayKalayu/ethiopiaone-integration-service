package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDmnRepository;
import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageDmnRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageFormRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfTaskRoleOverrideRepository;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageArtifacts;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageFormDraft;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageValidationInputs;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageLockConflictException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageValidationFailedException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageForm;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.DecisionInputDescriptor;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.ServiceTaskDescriptor;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The package use case: author a DRAFT bundle, describe it, validate it, declare
 * its DMN input bindings, and publish it.
 *
 * <p>Deploying is delegated, never reimplemented. The BPMN goes through
 * {@link CustomWorkflowEngineService#deploy} and each DMN through
 * {@link CustomWfDmnService#deploy}, because those are the only two places that
 * know how a {@code custom_wf_definition} version is numbered
 * ({@code max(version) + 1}, {@code active = true}) or how a DMN's
 * {@code decision_ids} are denormalised at deploy time. A second writer here
 * would drift from both on the first version bump.</p>
 *
 * <p>Ordering is forced by the schema: {@code wf_package.definition_id} is
 * {@code NOT NULL} with a foreign key, so the BPMN row must exist before the
 * package row, and the {@code wf_package_dmn} rows must follow the package row
 * (their own {@code package_id} foreign key).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WfPackageService {

    private final WfPackageRepository packageRepository;
    private final WfPackageDmnRepository packageDmnRepository;
    private final WfPackageFormRepository packageFormRepository;
    private final WfDmnInputBindingRepository bindingRepository;
    private final WfTaskRoleOverrideRepository roleOverrideRepository;
    private final FormDefinitionRepository formRepository;
    private final CustomWfDefinitionRepository definitionRepository;
    private final CustomWfDmnRepository dmnRepository;
    private final ServiceWorkflowBindingRepository serviceBindingRepository;
    private final CustomWorkflowEngineService engine;
    private final CustomWfDmnService dmnService;
    private final FormDefinitionService formDefinitionService;
    private final PackageDescriptorParser descriptorParser;
    private final PackageValidator validator;

    /**
     * Creates a DRAFT package from a BPMN plus zero or more DMN documents.
     *
     * <p>Deploys the BPMN and every DMN first, then writes the package row and
     * the {@code wf_package_dmn} membership. The result is a draft nothing can
     * run until {@link #publish(Long)} accepts it — deploy only stores the
     * models, it does not make them live.</p>
     */
    @Transactional
    public WfPackage createDraft(String packageKey, String name, String bpmnXml, List<String> dmnXmls) {
        return createDraft(packageKey, name, bpmnXml, dmnXmls, List.of());
    }

    /**
     * Creates a DRAFT package from a BPMN plus its DMN and form documents — the
     * Process Model upload (V45, section 45).
     *
     * <p>Each form goes through {@link FormDefinitionService#create} rather than
     * writing {@code form_definition} rows directly: the service anchor check
     * (A1), the type normalisation, the per-(service, type) version numbering and
     * the formKey normalisation are all its rules, and a package form is not an
     * exception to any of them. The forms are created <em>before</em> the BPMN
     * and DMN deploy so an unknown service id rejects the upload before anything
     * else is written. Membership is written after the package row
     * because {@code wf_package_form.package_id} has the same FK ordering the DMN
     * join has.</p>
     */
    @Transactional
    public WfPackage createDraft(String packageKey, String name, String bpmnXml, List<String> dmnXmls,
                                 List<PackageFormDraft> forms) {
        return createDraft(packageKey, name, bpmnXml, dmnXmls, forms, null);
    }

    /**
     * Creates a DRAFT workflow package bound to one catalog service (V47) — the
     * Malam "New → Workflow" flow. Identical to the unbound overload except that
     * a {@code serviceCatalogId} is recorded, making the package the service's
     * one live workflow.
     *
     * <p>A service may hold one DRAFT and one PUBLISHED package at a time (V48).
     * So: no active package → a fresh v1 DRAFT; only a PUBLISHED one → this is
     * the <em>next version</em>, and the caller's key is ignored in favour of the
     * live package's key (publishing the new DRAFT then retires the incumbent in
     * one transaction); an in-progress DRAFT → refused, because
     * {@code uq_wf_package_service_draft} allows one and the honest answer is
     * "keep editing the one you have". A {@code null} id keeps the legacy unbound
     * behaviour.</p>
     */
    @Transactional
    public WfPackage createDraft(String packageKey, String name, String bpmnXml, List<String> dmnXmls,
                                 List<PackageFormDraft> forms, UUID serviceCatalogId) {
        if (packageKey == null || packageKey.isBlank()) {
            throw new CustomWorkflowException("packageKey is required");
        }
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new CustomWorkflowException("bpmnXml (BPMN XML string) is required");
        }
        String key = packageKey.trim();

        if (serviceCatalogId != null) {
            WfPackage active = packageRepository.findActiveByServiceCatalogId(serviceCatalogId).orElse(null);
            if (active != null && active.status() == WfPackageStatus.DRAFT) {
                throw new CustomWorkflowException("Service " + serviceCatalogId
                        + " already has a DRAFT workflow (package " + active.id() + " '"
                        + active.packageKey() + "' v" + active.version()
                        + "). Open it from the server to keep editing, or publish it first.");
            }
            if (active != null && active.status() == WfPackageStatus.PUBLISHED) {
                // The author is starting a new version of a live workflow: reuse
                // the live key so this DRAFT is the next version of the same
                // package and publishing it retires the incumbent
                // (uq_wf_package_service_published is per service). The canvas's
                // own process id may differ — the package key belongs to the
                // service, not to whoever is drawing the diagram.
                key = active.packageKey();
            }
        }

        // The forms go first: A1's service check, the type/key normalisation and
        // the version numbering are all form_definition rules, and rejecting an
        // unknown service here keeps a bad upload from deploying a definition or
        // writing a package row at all — the @Transactional rollback covers the
        // production path, but a request this shape is wrong well before any
        // write is worth doing.
        List<FormDefinition> attachedForms = new ArrayList<>();
        for (PackageFormDraft draft : nonNull(forms)) {
            attachedForms.add(formDefinitionService.create(
                    draft.serviceId(), draft.serviceType(), draft.title(),
                    draft.schema(), draft.variableMapping(), draft.formKey()));
        }

        CustomWfDefinition definition = engine.deploy(key, name, bpmnXml);

        List<CustomWfDmn> deployed = new ArrayList<>();
        for (String dmnXml : nonBlank(dmnXmls)) {
            // dmnKey and name are left null so CustomWfDmnService takes them from
            // the document's <definitions id> and name, which is the same rule
            // the standalone DMN deploy endpoint applies.
            deployed.add(dmnService.deploy(null, null, dmnXml));
        }

        WfPackage saved = packageRepository.save(new WfPackage(
                null, key, name, nextVersion(key), WfPackageStatus.DRAFT,
                definition.id(), serviceCatalogId, null, null, null, 0L));

        if (!deployed.isEmpty()) {
            List<WfPackageDmn> links = deployed.stream()
                    .map(dmn -> new WfPackageDmn(saved.id(), dmn.id()))
                    .distinct()
                    .toList();
            packageDmnRepository.saveAll(links);
            log.info("Package '{}' v{} created as DRAFT with {} DMN graph(s) attached (definition {})",
                    key, saved.version(), links.size(), definition.id());
        } else {
            log.info("Package '{}' v{} created as DRAFT with no DMN (definition {})",
                    key, saved.version(), definition.id());
        }

        if (!attachedForms.isEmpty()) {
            packageFormRepository.saveAll(attachedForms.stream()
                    .map(form -> new WfPackageForm(saved.id(), form.id()))
                    .toList());
            log.info("Package '{}' v{} attached {} form(s): {}",
                    key, saved.version(), attachedForms.size(),
                    attachedForms.stream()
                            .map(f -> "form " + f.id() + (f.formKey() == null ? "" : " (" + f.formKey() + ")"))
                            .collect(Collectors.joining(", ")));
        }
        return saved;
    }

    /**
     * Forks a new DRAFT version of a package from a live one — the modeler's
     * "Open Package from Server…" save path for a PUBLISHED (or RETIRED)
     * package, which {@link #updateDraft} cannot edit in place.
     *
     * <p>The new row keeps the source's {@code package_key} and
     * {@code serviceCatalogId} and takes the next business version
     * ({@code max(version) + 1} for the key). It ships whatever artifacts the
     * caller supplies, exactly like {@link #createDraft}, so a forked version
     * may change the BPMN, the DMN set and the forms. Publishing it later
     * retires the incumbent PUBLISHED row of the same key (see
     * {@link #publish(Long)}), so the service's live workflow is replaced in one
     * transaction rather than displaced mid-flight.</p>
     *
     * <p>Refuses when the source is itself a DRAFT (save it in place instead) or
     * when the source's service already has a DRAFT — {@code
     * uq_wf_package_service_draft} allows one DRAFT per <em>service</em>, so a
     * second fork would be a database violation, reported here by name instead.
     * The check is deliberately service-scoped, not key-scoped: a stale DRAFT
     * left over from before the service was recorded on the row shares the key
     * but cannot collide with this write.</p>
     */
    @Transactional
    public WfPackage createVersionDraft(Long sourceId, String name, String bpmnXml,
                                        List<String> dmnXmls, List<PackageFormDraft> forms) {
        WfPackage source = get(sourceId);
        if (source.status() == WfPackageStatus.DRAFT) {
            throw new CustomWorkflowException("Package " + sourceId + " is a DRAFT;"
                    + " save it in place instead of forking a new version");
        }
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new CustomWorkflowException("bpmnXml (BPMN XML string) is required");
        }
        String key = source.packageKey();

        if (source.serviceCatalogId() != null) {
            boolean draftExists = packageRepository
                    .findActiveByServiceCatalogId(source.serviceCatalogId())
                    .map(p -> p.status() == WfPackageStatus.DRAFT)
                    .orElse(false);
            if (draftExists) {
                throw new CustomWorkflowException("A DRAFT version of '" + key
                        + "' already exists for this service;"
                        + " open and continue it instead of forking another");
            }
        }

        List<FormDefinition> attachedForms = new ArrayList<>();
        for (PackageFormDraft draft : nonNull(forms)) {
            attachedForms.add(formDefinitionService.create(
                    draft.serviceId(), draft.serviceType(), draft.title(),
                    draft.schema(), draft.variableMapping(), draft.formKey()));
        }

        CustomWfDefinition definition = engine.deploy(key, name, bpmnXml);

        List<CustomWfDmn> deployed = new ArrayList<>();
        for (String dmnXml : nonBlank(dmnXmls)) {
            deployed.add(dmnService.deploy(null, null, dmnXml));
        }

        WfPackage saved = packageRepository.save(new WfPackage(
                null, key, name, nextVersion(key), WfPackageStatus.DRAFT,
                definition.id(), source.serviceCatalogId(), null, null, null, 0L));

        if (!deployed.isEmpty()) {
            packageDmnRepository.saveAll(deployed.stream()
                    .map(dmn -> new WfPackageDmn(saved.id(), dmn.id()))
                    .distinct()
                    .toList());
        }
        if (!attachedForms.isEmpty()) {
            packageFormRepository.saveAll(attachedForms.stream()
                    .map(form -> new WfPackageForm(saved.id(), form.id()))
                    .toList());
        }
        log.info("Package '{}' v{} forked as a new DRAFT from v{} (id {}) with {} DMN, {} form(s), definition {}",
                key, saved.version(), source.version(), sourceId, deployed.size(), attachedForms.size(),
                definition.id());
        return saved;
    }

    /**
     * Saves an existing DRAFT in place (V47, {@code PUT /api/v1/packages/{id}}):
     * the BPMN, the DMN set and the form set are all re-deployed and re-attached
     * in one transaction, so "Save All" either lands every artifact or none.
     *
     * <p>Guarded by the optimistic-lock counter: {@code expectedLockVersion} must
     * match the stored {@code lockVersion}, otherwise a second author has saved
     * since this editor loaded the draft and the write is refused with {@link
     * PackageLockConflictException} rather than silently clobbering their work.</p>
     *
     * <p>The package ROW is updated, not replaced — its id, business {@code
     * version} and {@code serviceCatalogId} are preserved, and only the
     * {@code definitionId}, name and {@code updatedAt} move. The prior definition
     * and DMN rows are left in place (they are immutable history); only the
     * membership joins are re-declared, exactly as {@link #replaceBindings}
     * re-declares bindings.</p>
     */
    @Transactional
    public WfPackage updateDraft(Long id, String name, String bpmnXml, List<String> dmnXmls,
                                 List<PackageFormDraft> forms, long expectedLockVersion) {
        WfPackage pkg = get(id);
        if (pkg.status() != WfPackageStatus.DRAFT) {
            throw new CustomWorkflowException("Package " + id + " is " + pkg.status().name()
                    + "; only a DRAFT can be edited in place — create a new version instead");
        }
        if (expectedLockVersion != pkg.lockVersion()) {
            throw new PackageLockConflictException(id, expectedLockVersion, pkg.lockVersion());
        }
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new CustomWorkflowException("bpmnXml (BPMN XML string) is required");
        }
        String key = pkg.packageKey();

        List<FormDefinition> attachedForms = new ArrayList<>();
        for (PackageFormDraft draft : nonNull(forms)) {
            attachedForms.add(formDefinitionService.create(
                    draft.serviceId(), draft.serviceType(), draft.title(),
                    draft.schema(), draft.variableMapping(), draft.formKey()));
        }

        CustomWfDefinition definition = engine.deploy(key, name, bpmnXml);

        List<CustomWfDmn> deployed = new ArrayList<>();
        for (String dmnXml : nonBlank(dmnXmls)) {
            deployed.add(dmnService.deploy(null, null, dmnXml));
        }

        // Re-declare membership: replace, not merge, so an artifact the author
        // removed is actually dropped (mirrors replaceBindings).
        packageDmnRepository.deleteByPackage(id);
        if (!deployed.isEmpty()) {
            packageDmnRepository.saveAll(deployed.stream()
                    .map(dmn -> new WfPackageDmn(id, dmn.id()))
                    .distinct()
                    .toList());
        }
        packageFormRepository.deleteByPackage(id);
        if (!attachedForms.isEmpty()) {
            packageFormRepository.saveAll(attachedForms.stream()
                    .map(form -> new WfPackageForm(id, form.id()))
                    .toList());
        }

        WfPackage saved = packageRepository.save(new WfPackage(
                id, key, name, pkg.version(), WfPackageStatus.DRAFT, definition.id(),
                pkg.serviceCatalogId(), pkg.publishedAt(), pkg.createdAt(),
                LocalDateTime.now(), pkg.lockVersion() + 1));
        log.info("Package '{}' v{} DRAFT saved in place: definition {}, {} DMN, {} form(s), lock {} -> {}",
                key, saved.version(), definition.id(), deployed.size(), attachedForms.size(),
                expectedLockVersion, saved.lockVersion());
        return saved;
    }

    /**
     * The package's descriptor, recomputed from the stored BPMN and the DMN graphs
     * in {@code wf_package_dmn}. Nothing is cached: the models are the source of
     * truth, so a re-deployed definition is reflected on the next call.
     */
    @Transactional(readOnly = true)
    public PackageDescriptor descriptor(Long id) {
        WfPackage pkg = get(id);
        CustomWfDefinition definition = definitionRepository.findById(pkg.definitionId())
                .orElseThrow(() -> new CustomWorkflowException("Package " + id + " points at definition "
                        + pkg.definitionId() + ", which no longer exists"));
        return descriptorParser.parse(pkg.packageKey(), definition.bpmnXml(), attachedDmnXmls(id));
    }

    /**
     * Everything needed to reopen a package in the editor (GET
     * {@code /packages/{id}/artifacts}): the package row, its deployed BPMN XML,
     * and its attached DMN graphs and forms with the payloads an editor imports
     * — the XML, JSON Schema and variable mappings, not the runtime projection.
     *
     * <p>{@link #descriptor(Long)} is the opposite read: it answers "what will
     * this run?", whereas this answers "what was authored?".</p>
     */
    @Transactional(readOnly = true)
    public PackageArtifacts artifacts(Long id) {
        WfPackage pkg = get(id);
        CustomWfDefinition definition = definitionRepository.findById(pkg.definitionId())
                .orElseThrow(() -> new CustomWorkflowException("Package " + id + " points at definition "
                        + pkg.definitionId() + ", which no longer exists"));

        List<PackageArtifacts.DmnArtifact> dmns = packageDmnRepository.findByPackage(id).stream()
                .map(link -> dmnRepository.findById(link.dmnId()).orElse(null))
                .filter(Objects::nonNull)
                .map(dmn -> new PackageArtifacts.DmnArtifact(
                        dmn.id(), dmn.dmnKey(), dmn.name(), dmn.version(), dmn.dmnXml(), dmn.decisionIds()))
                .toList();

        List<PackageArtifacts.FormArtifact> forms = packageFormRepository.findByPackage(id).stream()
                .map(link -> formById(link.formId()).orElse(null))
                .filter(Objects::nonNull)
                .map(form -> new PackageArtifacts.FormArtifact(
                        form.id(),
                        form.serviceId() == null ? null : form.serviceId().toString(),
                        form.serviceType(), form.formKey(), form.title(), form.version(),
                        form.status() == null ? null : form.status().name(),
                        form.fields(), form.variableMapping()))
                .toList();

        return new PackageArtifacts(
                pkg.id(), pkg.packageKey(), pkg.name(), pkg.version(), pkg.status().name(),
                pkg.definitionId(),
                pkg.serviceCatalogId() == null ? null : pkg.serviceCatalogId().toString(),
                pkg.lockVersion(),
                definition.bpmnXml(), dmns, forms);
    }

    /** The publish gate, callable on its own so an author can check before trying. */
    @Transactional
    public ValidationReport validate(Long id) {
        autoBindUnboundInputsFromForms(id);
        return validator.validate(descriptor(id), validationInputs(id));
    }

    /**
     * The modeler flow (V45) ships a package's intake form whose field names are
     * the DMN input names — the same names the runtime reads from the instance
     * variables when a {@code FORM_FIELD} binding fires. But {@link PackageValidator}
     * rejects any referenced decision input that has no {@code wf_dmn_input_binding}
     * and is not a task's output variable ({@code DMN_INPUT_UNBOUND}), and nothing
     * in the modeler exposes the bindings editor, so a fresh modeler package could
     * never pass validate/publish without a manual {@code /packages/{id}/bindings}
     * call. This closes that gap: before the shape check runs, every unbound input
     * whose name is a field key on a form this package can reach is bound
     * (source {@code FORM_FIELD}, form field key = input name).
     *
     * <p>Idempotent — already bound inputs are skipped, so re-validation after a
     * successful run creates nothing. Inputs with no matching field stay unbound
     * and the validator still reports them, which is the authorial error the
     * check exists to catch (a typo in the DMN input or the form field).</p>
     */
    private void autoBindUnboundInputsFromForms(Long packageId) {
        PackageDescriptor descriptor = descriptor(packageId);

        Set<String> bound = bindingRepository.findByPackage(packageId).stream()
                .map(b -> b.decisionId() + "#" + b.inputName())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> producedByTasks = descriptor.serviceTasks().stream()
                .map(ServiceTaskDescriptor::resultVariable)
                .filter(v -> v != null && !v.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> fieldKeys = reachableFormFieldKeys(packageId);

        List<WfDmnInputBinding> created = new ArrayList<>();
        for (Map.Entry<String, String> caller : referencedDecisions(descriptor).entrySet()) {
            String decisionId = caller.getKey();
            descriptor.decision(decisionId).ifPresent(decision ->
                    decision.inputs().forEach(input -> {
                                String key = decisionId + "#" + input.name();
                                if (bound.contains(key) || producedByTasks.contains(input.name())
                                        || !fieldKeys.contains(input.name())) {
                                    return;
                                }
                                created.add(new WfDmnInputBinding(
                                        null, packageId, decisionId, input.name(),
                                        WfDmnInputBindingSource.FORM_FIELD, input.name(),
                                        null, null, null));
                                bound.add(key);
                            }));
        }

        if (created.isEmpty()) {
            return;
        }
        bindingRepository.saveAll(created);
        log.info("Package {} auto-bound {} DMN input(s) to same-named form fields: {}",
                packageId, created.size(),
                created.stream().map(b -> b.decisionId() + "#" + b.inputName())
                        .sorted()
                        .collect(Collectors.joining(", ")));
    }

    /** decisionId -> the element id of the first task that calls it. */
    private static Map<String, String> referencedDecisions(PackageDescriptor descriptor) {
        Map<String, String> callers = new LinkedHashMap<>();
        for (ServiceTaskDescriptor task : descriptor.serviceTasks()) {
            if (task.decisionId() != null && !task.decisionId().isBlank()) {
                callers.putIfAbsent(task.decisionId(), task.elementId());
            }
        }
        return callers;
    }

    /**
     * The field keys auto-binding may match: the union of the fields on the
     * forms this package attaches (its own intake forms) and the fields on the
     * forms of the services routed to it. The attached forms are the natural
     * author intent and work before a service is bound; the routed forms keep a
     * package that references an existing standalone form working too.
     */
    private Set<String> reachableFormFieldKeys(Long packageId) {
        Set<Long> attachedIds = packageFormRepository.findByPackage(packageId).stream()
                .map(WfPackageForm::formId)
                .collect(Collectors.toSet());
        Set<Long> targetIds = targetForms(packageId).stream()
                .map(FormDefinition::id)
                .collect(Collectors.toSet());
        Set<String> keys = new LinkedHashSet<>();
        for (FormDefinition form : formRepository.list()) {
            if (attachedIds.contains(form.id()) || targetIds.contains(form.id())) {
                keys.addAll(fieldKeysOf(form));
            }
        }
        return keys;
    }

    private static List<String> fieldKeysOf(FormDefinition form) {
        Map<String, Object> fields = form.fields();
        if (fields != null && fields.get("properties") instanceof Map<?, ?> props) {
            return props.keySet().stream()
                    .map(String::valueOf)
                    .filter(key -> !key.isBlank())
                    .toList();
        }
        return List.of();
    }

    /**
     * The definition key this package deploys under (P3) — what
     * {@code service_workflow_binding.bpmn_process_id} must carry so the
     * package is routable: custom-engine resolution is
     * {@code findLatestActive(bpmnProcessId)} against this key, not the raw
     * {@code <process id>} attribute of the BPMN.
     *
     * <p>Reuses {@link #get}'s not-found rule and the descriptor's dangling
     * definition rule, so a package nobody can publish also cannot be
     * bound.</p>
     */
    @Transactional(readOnly = true)
    public String definitionKey(Long id) {
        WfPackage pkg = get(id);
        return definitionRepository.findById(pkg.definitionId())
                .orElseThrow(() -> new CustomWorkflowException("Package " + id + " points at definition "
                        + pkg.definitionId() + ", which no longer exists"))
                .definitionKey();
    }

    /**
     * Publishes a package, refusing while it has validation errors.
     *
     * <p>The report is computed and the exception raised before the first write,
     * so a rejected publish leaves {@code status} and {@code published_at}
     * exactly as they were — the status change is not undone by a rollback, it
     * simply never happens.</p>
     *
     * <p>Publishing a new version retires the incumbent of the same key in the
     * same transaction, because {@code uq_wf_package_published} is a unique
     * index on {@code package_key WHERE status = 'PUBLISHED'}: two live versions
     * of one key are rejected by the database, and the endpoint would otherwise
     * have to guess which to demote.</p>
     */
    @Transactional
    public WfPackage publish(Long id) {
        WfPackage pkg = get(id);
        if (pkg.status() == WfPackageStatus.RETIRED) {
            throw new CustomWorkflowException("Package " + id + " is RETIRED; create a new DRAFT version"
                    + " of '" + pkg.packageKey() + "' instead of re-publishing it");
        }

        ValidationReport report = validate(id);
        if (report.hasErrors()) {
            throw new PackageValidationFailedException(id, report);
        }

        requirePublishableReferences(id);

        LocalDateTime now = LocalDateTime.now();

        // V45: the package's forms go live in the same transaction as the
        // package, so a PUBLISHED package never points at DRAFT forms. Each
        // promotion retires the incumbent of its (service_id, service_type)
        // through FormDefinitionService.publish, which is the only code that
        // knows that rule.
        for (WfPackageForm link : packageFormRepository.findByPackage(id)) {
            FormDefinition publishedForm = formDefinitionService.publish(link.formId());
            log.info("Package {} promoted form {} ('{}') to PUBLISHED v{}",
                    id, publishedForm.id(), publishedForm.formKey(), publishedForm.version());
        }

        packageRepository.findPublishedByKey(pkg.packageKey())
                .filter(incumbent -> !Objects.equals(incumbent.id(), pkg.id()))
                .ifPresent(incumbent -> {
                    packageRepository.save(new WfPackage(
                            incumbent.id(), incumbent.packageKey(), incumbent.name(), incumbent.version(),
                            WfPackageStatus.RETIRED, incumbent.definitionId(), incumbent.serviceCatalogId(),
                            incumbent.publishedAt(), incumbent.createdAt(), now,
                            incumbent.lockVersion() + 1));
                    log.info("Package '{}' v{} retired by the publication of v{}",
                            incumbent.packageKey(), incumbent.version(), pkg.version());
                });

        // The retirement must be a statement of its own, not an update left for
        // the pre-commit flush. Both rows are already managed by this point (this
        // package by get(id), the incumbent by findPublishedByKey), so Hibernate
        // would issue the two UPDATEs in a flush order of its own choosing — and
        // publishing first would leave the partial unique index
        // uq_wf_package_published holding two live rows for the key.
        packageRepository.flush();

        WfPackage published = packageRepository.save(new WfPackage(
                pkg.id(), pkg.packageKey(), pkg.name(), pkg.version(),
                WfPackageStatus.PUBLISHED, pkg.definitionId(), pkg.serviceCatalogId(), now,
                pkg.createdAt(), now, pkg.lockVersion() + 1));
        log.info("Package '{}' v{} published ({} warning(s))",
                published.packageKey(), published.version(), report.warnings().size());
        return published;
    }

    /**
     * Replaces the package's {@code wf_dmn_input_binding} set in one call.
     *
     * <p>Replace, not merge: the request is the complete desired state. A
     * {@code (decisionId, inputName)} already present keeps its row id so the
     * write is an UPDATE, anything else is an INSERT, and a row the caller
     * dropped is deleted. Append-only would leave bindings for inputs that are no
     * longer bound, which would then satisfy validation for the wrong input.</p>
     */
    @Transactional
    public List<WfDmnInputBinding> replaceBindings(Long id, List<WfDmnInputBinding> requested) {
        WfPackage pkg = get(id);
        if (pkg.status() == WfPackageStatus.RETIRED) {
            throw new CustomWorkflowException("Package " + id + " is RETIRED; its bindings are frozen"
                    + " because running instances still read them");
        }

        Map<String, WfDmnInputBinding> existing = new LinkedHashMap<>();
        for (WfDmnInputBinding row : bindingRepository.findByPackage(id)) {
            existing.put(bindingKey(row.decisionId(), row.inputName()), row);
        }

        Set<String> seen = new LinkedHashSet<>();
        List<WfDmnInputBinding> upserts = new ArrayList<>();
        for (WfDmnInputBinding row : requested == null ? List.<WfDmnInputBinding>of() : requested) {
            requireShape(row);
            String key = bindingKey(row.decisionId(), row.inputName());
            if (!seen.add(key)) {
                throw new CustomWorkflowException("Duplicate binding for '" + key
                        + "' in the request; (decisionId, inputName) is unique per package");
            }
            WfDmnInputBinding prior = existing.get(key);
            upserts.add(new WfDmnInputBinding(
                    prior == null ? null : prior.id(), pkg.id(), row.decisionId(), row.inputName(),
                    row.source(), row.formFieldKey(), row.derivedFrom(), row.derivedMap(),
                    row.constantValue()));
        }

        bindingRepository.deleteByPackage(id);
        List<WfDmnInputBinding> saved = bindingRepository.saveAll(upserts);
        log.info("Package {} bindings replaced: {} row(s)", id, saved.size());
        return saved;
    }

    /**
     * The A9 shape check, run before the write so a malformed row is a 400 naming
     * the row rather than a {@code 23514} CHECK violation. The migration still
     * enforces it — this is a better message, not a weaker rule.
     */
    private static void requireShape(WfDmnInputBinding row) {
        if (row == null || row.decisionId() == null || row.decisionId().isBlank()) {
            throw new CustomWorkflowException("Each binding needs a decisionId");
        }
        if (row.inputName() == null || row.inputName().isBlank()) {
            throw new CustomWorkflowException("Binding for decision '" + row.decisionId() + "' needs an inputName");
        }
        String where = row.decisionId() + "#" + row.inputName();
        if (row.source() == null) {
            throw new CustomWorkflowException("Binding '" + where + "' needs a source: FORM_FIELD, DERIVED"
                    + " or CONSTANT");
        }
        switch (row.source()) {
            case FORM_FIELD -> {
                requirePresent(where, "formFieldKey", row.formFieldKey());
                requireAbsent(where, "derivedFrom", row.derivedFrom());
                requireAbsent(where, "derivedMap", row.derivedMap());
                requireAbsent(where, "constantValue", row.constantValue());
            }
            case DERIVED -> {
                requireAbsent(where, "formFieldKey", row.formFieldKey());
                requirePresent(where, "derivedFrom", row.derivedFrom());
                // derived_map is mandatory for DERIVED (A9): an identity remap is
                // written as {} so "remapped" and "not declared" stay distinguishable.
                if (row.derivedMap() == null) {
                    throw new CustomWorkflowException("Binding '" + where + "' is DERIVED and must carry a"
                            + " derivedMap; use {} for an identity remap (chk_wf_dmn_binding_shape)");
                }
                requireAbsent(where, "constantValue", row.constantValue());
            }
            case CONSTANT -> {
                requireAbsent(where, "formFieldKey", row.formFieldKey());
                requireAbsent(where, "derivedFrom", row.derivedFrom());
                requireAbsent(where, "derivedMap", row.derivedMap());
                if (row.constantValue() == null) {
                    throw new CustomWorkflowException("Binding '" + where + "' is CONSTANT and must carry a"
                            + " constantValue (chk_wf_dmn_binding_shape)");
                }
            }
        }
    }

    private static void requirePresent(String where, String field, Object value) {
        if (value == null || (value instanceof String s && s.isBlank())) {
            throw new CustomWorkflowException("Binding '" + where + "' is missing " + field);
        }
    }

    private static void requireAbsent(String where, String field, Object value) {
        if (value != null) {
            throw new CustomWorkflowException("Binding '" + where + "' must not set " + field
                    + "; exactly one source shape is permitted (chk_wf_dmn_binding_shape)");
        }
    }

    private static String bindingKey(String decisionId, String inputName) {
        return decisionId + "#" + inputName;
    }

    /** Gathers the things the descriptor cannot know, for the validator. */
    private PackageValidationInputs validationInputs(Long packageId) {
        return new PackageValidationInputs(
                attachedDecisionIds(packageId),
                bindingRepository.findByPackage(packageId),
                roleOverrideRepository.findByPackage(packageId),
                targetForms(packageId),
                resolvableFormKeys(packageId));
    }

    /**
     * Every {@code formKey} that will resolve once this package publishes —
     * exactly what {@code GET /api/v1/forms/by-key/{key}} is asked at runtime.
     *
     * <p>Three sources, all of which the runtime lookup can satisfy: the keys on
     * forms this package attaches (they become PUBLISHED in the publish
     * transaction), the keys on the service-routed forms, and every key already
     * PUBLISHED anywhere. A key in none of the three is a typo or a form the
     * author forgot to ship with the package.</p>
     */
    private Set<String> resolvableFormKeys(Long packageId) {
        Set<String> keys = new LinkedHashSet<>();
        for (WfPackageForm link : packageFormRepository.findByPackage(packageId)) {
            formById(link.formId()).map(FormDefinition::formKey)
                    .filter(k -> k != null && !k.isBlank())
                    .ifPresent(keys::add);
        }
        for (FormDefinition form : targetForms(packageId)) {
            if (form.formKey() != null && !form.formKey().isBlank()) {
                keys.add(form.formKey());
            }
        }
        for (FormDefinition form : formRepository.list()) {
            if (form.status() == FormDefinitionStatus.PUBLISHED
                    && form.formKey() != null && !form.formKey().isBlank()) {
                keys.add(form.formKey());
            }
        }
        return keys;
    }

    private Optional<FormDefinition> formById(Long formId) {
        return formRepository.list().stream()
                .filter(f -> Objects.equals(f.id(), formId))
                .findFirst();
    }

    private Set<String> attachedDecisionIds(Long packageId) {
        Set<String> decisionIds = new LinkedHashSet<>();
        for (WfPackageDmn link : packageDmnRepository.findByPackage(packageId)) {
            dmnRepository.findById(link.dmnId())
                    .ifPresent(dmn -> decisionIds.addAll(dmn.decisionIds()));
        }
        return decisionIds;
    }

    private List<String> attachedDmnXmls(Long packageId) {
        return packageDmnRepository.findByPackage(packageId).stream()
                .map(link -> dmnRepository.findById(link.dmnId()).orElse(null))
                .filter(Objects::nonNull)
                .map(CustomWfDmn::dmnXml)
                .toList();
    }

    /**
     * The forms a {@code FORM_FIELD} binding may legitimately read: those of
     * every service routed to this package.
     *
     * <p>{@code ServiceWorkflowBindingRepository} has no package-scoped finder,
     * so this reads the binding list and filters here rather than adding a query
     * to a core-module port for one call site. That is a deliberate trade, not an
     * oversight: the binding table is a handful of rows per service, and the
     * alternative touches a port the non-package read paths already depend on.</p>
     *
     * <p>All statuses count. A package is normally authored against a form that
     * is still a DRAFT, and rejecting that would force publishing the form before
     * the process that reads it.</p>
     */
    private List<FormDefinition> targetForms(Long packageId) {
        Set<UUID> serviceIds = boundServiceIds(packageId);
        if (serviceIds.isEmpty()) {
            return List.of();
        }
        return formRepository.list().stream()
                .filter(form -> serviceIds.contains(form.serviceId()))
                .toList();
    }

    /** The services routed to this package, deduplicated. */
    private Set<UUID> boundServiceIds(Long packageId) {
        return serviceBindingRepository.findAll().stream()
                .filter(binding -> packageId.equals(binding.getPackageId()))
                .map(ServiceWorkflowBinding::getServiceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * Publish-time gate: every artifact the package pins must itself be live.
     *
     * <p>{@link PackageValidator} deliberately tolerates drafts, because a
     * package is normally authored while the form and decisions it references are
     * still being written. That tolerance is correct for a <em>draft</em> package
     * and wrong for a published one: a running instance pins its DMN set and a
     * citizen fills a form version, so publishing against a draft would freeze a
     * reference that is allowed to change underneath it. So the two checks live
     * in different places on purpose - shape here, lifecycle at publication.</p>
     *
     * <p>All problems are reported at once rather than one per attempt, so
     * fixing a package does not take one round trip per missing publication.</p>
     */
    private void requirePublishableReferences(Long packageId) {
        List<String> problems = new ArrayList<>();

        List<WfPackageDmn> links = packageDmnRepository.findByPackage(packageId);
        List<WfPackageDmn> updated = new ArrayList<>();
        boolean refreshed = false;
        for (WfPackageDmn link : links) {
            CustomWfDmn dmn = dmnRepository.findById(link.dmnId()).orElse(null);
            if (dmn == null) {
                problems.add("DMN " + link.dmnId() + " is attached to the package but no longer exists");
                updated.add(link);
                continue;
            }
            if (!"PUBLISHED".equals(dmn.status())) {
                java.util.Optional<CustomWfDmn> latest = dmnRepository.findByDmnKeyAndStatus(dmn.dmnKey(), "PUBLISHED");
                if (latest.isPresent() && !java.util.Objects.equals(latest.get().id(), dmn.id())) {
                    log.info("Package {} updated DMN reference v{} -> v{}", packageId, dmn.version(), latest.get().version());
                    updated.add(new WfPackageDmn(packageId, latest.get().id()));
                    refreshed = true;
                    continue;
                }
                problems.add("DMN '" + dmn.dmnKey() + "' v" + dmn.version()
                        + " is not published; publish it before publishing the package");
            }
            updated.add(link);
        }
        if (refreshed) {
            packageDmnRepository.deleteByPackage(packageId);
            packageDmnRepository.saveAll(updated);
        }

        List<FormDefinition> forms = formRepository.list();
        for (UUID serviceId : boundServiceIds(packageId)) {
            boolean hasPublished = forms.stream()
                    .anyMatch(form -> serviceId.equals(form.serviceId())
                            && form.status() == FormDefinitionStatus.PUBLISHED);
            if (!hasPublished) {
                problems.add("service " + serviceId + " has no PUBLISHED form; "
                        + "publish one before publishing the package");
            }
        }

        // The package's own forms (V45): publish promotes each attached row
        // DRAFT -> PUBLISHED, so every one of them must still be promotable, and
        // no key may already be owned by a published form of another lineage
        // (uq_form_definition_key_published). Both are judged here, before the
        // first write, so a clash is one aggregated 400 rather than a constraint
        // violation half-way through the promotion.
        List<WfPackageForm> attachedForms = packageFormRepository.findByPackage(packageId);
        Map<String, FormDefinition> attachedByKey = new LinkedHashMap<>();
        for (WfPackageForm link : attachedForms) {
            FormDefinition form = formById(link.formId()).orElse(null);
            if (form == null) {
                problems.add("form " + link.formId() + " is attached to the package but no longer exists");
                continue;
            }
            if (form.status() == FormDefinitionStatus.RETIRED) {
                problems.add("form " + form.id() + (form.formKey() == null ? "" : " ('" + form.formKey() + "')")
                        + " is RETIRED; a retired form cannot be re-published — attach a DRAFT or"
                        + " PUBLISHED version instead");
                continue;
            }
            String key = form.formKey();
            if (key == null || key.isBlank()) {
                continue;
            }
            FormDefinition sameLineage = attachedByKey.get(key);
            if (sameLineage != null
                    && !(Objects.equals(sameLineage.serviceId(), form.serviceId())
                         && Objects.equals(sameLineage.serviceType(), form.serviceType()))) {
                problems.add("formKey '" + key + "' is attached twice for different service lineages (form "
                        + sameLineage.id() + " of service " + sameLineage.serviceId() + " and form " + form.id()
                        + " of service " + form.serviceId() + "); one PUBLISHED row per key is all"
                        + " uq_form_definition_key_published allows");
            } else if (sameLineage == null) {
                attachedByKey.put(key, form);
            }
            formRepository.findPublishedForKey(key)
                    .filter(other -> !Objects.equals(other.id(), form.id()))
                    .filter(other -> !(Objects.equals(other.serviceId(), form.serviceId())
                            && Objects.equals(other.serviceType(), form.serviceType())))
                    .ifPresent(other -> problems.add("formKey '" + key + "' is already PUBLISHED by form "
                            + other.id() + " of service " + other.serviceId()
                            + "; choose another key for this package's form " + form.id()));
        }

        if (!problems.isEmpty()) {
            throw new CustomWorkflowException("Package " + packageId
                    + " cannot be published because referenced artifacts are not live: "
                    + String.join("; ", problems));
        }
    }

    private int nextVersion(String packageKey) {
        return packageRepository.list().stream()
                .filter(p -> p.packageKey().equals(packageKey))
                .mapToInt(WfPackage::version)
                .max()
                .orElse(0) + 1;
    }

    @Transactional(readOnly = true)
    public WfPackage get(Long id) {
        return packageRepository.findById(id)
                .orElseThrow(() -> new CustomWorkflowException("Package not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<WfPackage> list() {
        return packageRepository.list();
    }

    /** Every DRAFT or PUBLISHED package — the services that already own a workflow. */
    @Transactional(readOnly = true)
    public List<WfPackage> listActive() {
        return packageRepository.listActive();
    }

    private static List<String> nonBlank(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    private static List<PackageFormDraft> nonNull(List<PackageFormDraft> forms) {
        return forms == null ? List.of() : forms;
    }
}
